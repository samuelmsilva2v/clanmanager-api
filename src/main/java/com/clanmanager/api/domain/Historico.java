package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.model.Retrato;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/** Participação das contas de uma pessoa, da mais recente para a mais antiga. */
public record Historico(List<NaGuerra> guerras, List<NaLiga> liga, List<NaRaide> raides, List<NoMes> jogos,
		List<NoMes> doacoes) {

	/** Ataques por fim de semana, sem contar o bônus que o jogador ganha ao terminar um distrito. */
	static final int ATAQUES_DA_RAIDE = 5;

	// Os Jogos do Clã começam no dia 22 às 8h UTC. Recuando isso, um ponto visto até o dia 22 seguinte cai no mês certo.
	private static final Duration INICIO_DOS_JOGOS = Duration.ofDays(21).plusHours(8);

	/** "encerrada" falso com o fim no passado = o app estava desligado no fim, e os dados são parciais. */
	public record NaGuerra(String conta, String adversario, Instant fim, boolean encerrada, int ataques, int limite,
			int estrelas, int destruicaoMedia) {
	}

	public record NaLiga(String conta, String temporada, int dias, int ataques, int estrelas, int destruicaoMedia) {
	}

	public record NaRaide(String conta, Instant inicio, int ataques, int limite, int ouro) {
	}

	public record NoMes(String conta, YearMonth mes, long total) {
	}

	private record Desempenho(int ataques, int estrelas, int destruicao) {

		static final Desempenho ZERO = new Desempenho(0, 0, 0);

		static Desempenho de(JsonNode ataques) {
			Desempenho soma = ZERO;
			for (JsonNode a : ataques) {
				soma = soma.mais(new Desempenho(1, a.path("stars").asInt(), a.path("destructionPercentage").asInt()));
			}
			return soma;
		}

		Desempenho mais(Desempenho outro) {
			return new Desempenho(ataques + outro.ataques, estrelas + outro.estrelas, destruicao + outro.destruicao);
		}

		int media() {
			return ataques == 0 ? 0 : Math.round((float) destruicao / ataques);
		}
	}

	public static Historico de(List<Conta> contas, List<Guerra> guerras, List<Raide> raides,
			Function<String, List<Retrato>> retratosDaConta, ZoneId fuso) {
		List<NaGuerra> naGuerra = new ArrayList<>();
		Map<String, Map<Conta, List<Desempenho>>> porTemporada = new TreeMap<>(Comparator.reverseOrder());
		for (Guerra guerra : guerras) {
			if (guerra.getEstado().equals("preparation")) {
				continue;
			}
			JsonNode dados = ler(guerra.getDados());
			boolean somosClan = guerra.getClaTag().equals(dados.path("clan").path("tag").asString());
			JsonNode nos = dados.path(somosClan ? "clan" : "opponent");
			String adversario = dados.path(somosClan ? "opponent" : "clan").path("name").asString("");
			for (Conta conta : contas) {
				JsonNode membro = buscar(nos.path("members"), conta.getTag());
				if (membro == null) {
					continue;
				}
				Desempenho d = Desempenho.de(membro.path("attacks"));
				if (guerra.getTemporada() == null) {
					naGuerra.add(new NaGuerra(conta.getNome(), adversario, guerra.getFim(),
							guerra.getEstado().equals("warEnded"), d.ataques(), dados.path("attacksPerMember").asInt(),
							d.estrelas(), d.media()));
				}
				else {
					porTemporada.computeIfAbsent(guerra.getTemporada(), t -> new LinkedHashMap<>())
							.computeIfAbsent(conta, c -> new ArrayList<>()).add(d);
				}
			}
		}
		List<NaLiga> naLiga = new ArrayList<>();
		porTemporada.forEach((temporada, porConta) -> porConta.forEach((conta, dias) -> {
			Desempenho soma = dias.stream().reduce(Desempenho.ZERO, Desempenho::mais);
			naLiga.add(new NaLiga(conta.getNome(), temporada, dias.size(), soma.ataques(), soma.estrelas(), soma.media()));
		}));

		List<NaRaide> naRaide = new ArrayList<>();
		for (Raide raide : raides) {
			JsonNode membros = ler(raide.getDados()).path("members");
			for (Conta conta : contas) {
				JsonNode membro = buscar(membros, conta.getTag());
				if (membro != null) {
					naRaide.add(new NaRaide(conta.getNome(), raide.getInicio(), membro.path("attacks").asInt(),
							membro.path("attackLimit").asInt() + membro.path("bonusAttackLimit").asInt(),
							membro.path("capitalResourcesLooted").asInt()));
				}
				// A API só lista quem atacou: quem estava no clã a raide inteira e não aparece ficou no zero.
				else if (estavaNoCla(conta, raide)) {
					naRaide.add(new NaRaide(conta.getNome(), raide.getInicio(), 0, ATAQUES_DA_RAIDE, 0));
				}
			}
		}

		List<NoMes> jogos = new ArrayList<>();
		List<NoMes> doacoes = new ArrayList<>();
		for (Conta conta : contas) {
			List<Retrato> retratos = retratosDaConta.apply(conta.getTag());
			jogos.addAll(porMes(conta, retratos, Retrato::getJogosTotal,
					i -> YearMonth.from(i.minus(INICIO_DOS_JOGOS).atZone(ZoneOffset.UTC))));
			doacoes.addAll(porMes(conta, retratos, Retrato::getDoacoesTotal, i -> YearMonth.from(i.atZone(fuso))));
		}
		Comparator<NoMes> recentes = Comparator.comparing(NoMes::mes).reversed();
		jogos.sort(recentes);
		doacoes.sort(recentes);
		return new Historico(naGuerra, naLiga, naRaide, jogos, doacoes);
	}

	/** Soma, em cada mês, quanto o total da vida da conta cresceu entre um retrato e o seguinte. */
	private static List<NoMes> porMes(Conta conta, List<Retrato> retratos, ToLongFunction<Retrato> total,
			Function<Instant, YearMonth> mes) {
		Map<YearMonth, Long> soma = new TreeMap<>();
		for (int i = 1; i < retratos.size(); i++) {
			long ganho = total.applyAsLong(retratos.get(i)) - total.applyAsLong(retratos.get(i - 1));
			if (ganho > 0) {
				soma.merge(mes.apply(retratos.get(i).getColetadoEm()), ganho, Long::sum);
			}
		}
		return soma.entrySet().stream().map(e -> new NoMes(conta.getNome(), e.getKey(), e.getValue())).toList();
	}

	private static boolean estavaNoCla(Conta conta, Raide raide) {
		return conta.getEntrouEm() != null && conta.getEntrouEm().isBefore(raide.getInicio())
				&& (conta.isNoCla() || conta.getSaiuEm().isAfter(raide.getFim()));
	}

	private static JsonNode buscar(JsonNode membros, String tag) {
		for (JsonNode membro : membros) {
			if (tag.equals(membro.path("tag").asString())) {
				return membro;
			}
		}
		return null;
	}

	private static JsonNode ler(String dados) {
		return JsonMapper.shared().readTree(dados);
	}
}
