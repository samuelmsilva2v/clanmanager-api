package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.GrupoCwl;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Uma temporada da CWL. "guerra" é a do dia; "proxima" só existe com a preparação do dia seguinte já sorteada. */
public record Liga(String temporada, boolean encerrada, int dia, int dias, GuerraAtual guerra, Proxima proxima,
		List<Colocado> classificacao, List<Inscrito> resumo) {

	private static final int BONUS_DA_VITORIA = 10;

	public record Proxima(int dia, Instant inicio, List<Escalado> contas) {
	}

	public record Escalado(String nome, int cv, String pessoa) {
	}

	/** Estrelas com o bônus de 10 por vitória, como no jogo; destruição é a média por guerra. */
	public record Colocado(String nome, boolean nosso, int estrelas, double destruicao, int vitorias) {
	}

	/** "dias" são as guerras já começadas em que a conta foi escalada; "perdidos", os ataques que não fez. */
	public record Inscrito(String nome, int cv, String pessoa, int dias, int ataques, int perdidos, int estrelas,
			int destruicaoMedia) {
	}

	/** "guerras" são todas as do grupo na temporada, em ordem de início. */
	public static Liga de(GrupoCwl grupo, List<Guerra> guerras, List<Conta> contas, List<Pessoa> pessoas, Clock relogio) {
		JsonNode dados = JsonMapper.shared().readTree(grupo.getDados());
		Map<String, Pessoa> donos = Pendente.donos(contas, pessoas);
		Instant agora = Instant.now(relogio);
		Map<String, Integer> diaDaGuerra = new HashMap<>();
		int dias = 0;
		for (JsonNode rodada : dados.path("rounds")) {
			dias++;
			for (JsonNode tag : rodada.path("warTags")) {
				diaDaGuerra.put(tag.asString(), dias);
			}
		}
		List<Guerra> nossas = guerras.stream().filter(Guerra::isNossa).toList();
		// A de hoje é a última que começou; antes da primeira batalha, a que está em preparação.
		Guerra hoje = nossas.stream().filter(g -> !g.getInicio().isAfter(agora)).reduce((a, b) -> b)
				.orElse(nossas.isEmpty() ? null : nossas.getFirst());
		Guerra amanha = nossas.stream().filter(g -> g != hoje && g.getInicio().isAfter(agora)).findFirst().orElse(null);
		int dia = hoje == null ? 0 : diaDaGuerra.getOrDefault(hoje.getId(), nossas.indexOf(hoje) + 1);
		boolean encerrada = dados.path("state").asString("").equals("ended")
				|| (hoje != null && dia == dias && !agora.isBefore(hoje.getFim()));
		return new Liga(grupo.getTemporada(), encerrada, dia, dias,
				hoje == null ? null : GuerraAtual.de(hoje, contas, pessoas, relogio),
				amanha == null ? null : proxima(amanha, diaDaGuerra.getOrDefault(amanha.getId(), dia + 1), donos),
				classificacao(grupo.getClaTag(), dados, guerras),
				resumo(grupo.getClaTag(), dados, nossas.stream().filter(g -> !g.getInicio().isAfter(agora)).toList(), donos));
	}

	private static Proxima proxima(Guerra guerra, int dia, Map<String, Pessoa> donos) {
		List<Escalado> contas = new ArrayList<>();
		for (JsonNode m : DadosDaGuerra.de(guerra).nos().path("members")) {
			contas.add(new Escalado(m.path("name").asString(), m.path("townhallLevel").asInt(),
					nomeDoDono(donos, m.path("tag").asString())));
		}
		contas.sort(Comparator.comparing(Escalado::cv).reversed().thenComparing(Escalado::nome));
		return new Proxima(dia, guerra.getInicio(), contas);
	}

	private static List<Colocado> classificacao(String claTag, JsonNode dados, List<Guerra> guerras) {
		record Soma(int guerras, int estrelas, double destruicao, int vitorias) {
		}
		Map<String, Soma> somas = new HashMap<>();
		for (Guerra guerra : guerras) {
			if (guerra.getEstado().equals("preparation")) {
				continue;
			}
			JsonNode g = JsonMapper.shared().readTree(guerra.getDados());
			for (String lado : List.of("clan", "opponent")) {
				JsonNode nos = g.path(lado);
				JsonNode eles = g.path(lado.equals("clan") ? "opponent" : "clan");
				boolean venceu = guerra.getEstado().equals("warEnded") && venceu(nos, eles);
				somas.merge(nos.path("tag").asString(),
						new Soma(1, nos.path("stars").asInt() + (venceu ? BONUS_DA_VITORIA : 0),
								nos.path("destructionPercentage").asDouble(), venceu ? 1 : 0),
						(a, b) -> new Soma(a.guerras + b.guerras, a.estrelas + b.estrelas, a.destruicao + b.destruicao,
								a.vitorias + b.vitorias));
			}
		}
		List<Colocado> colocados = new ArrayList<>();
		for (JsonNode cla : dados.path("clans")) {
			String tag = cla.path("tag").asString();
			Soma soma = somas.getOrDefault(tag, new Soma(1, 0, 0, 0));
			colocados.add(new Colocado(cla.path("name").asString(), tag.equals(claTag), soma.estrelas(),
					soma.destruicao() / soma.guerras(), soma.vitorias()));
		}
		colocados.sort(Comparator.comparing(Colocado::estrelas).thenComparing(Colocado::destruicao).reversed());
		return colocados;
	}

	private static boolean venceu(JsonNode nos, JsonNode eles) {
		int estrelas = nos.path("stars").asInt() - eles.path("stars").asInt();
		return estrelas > 0 || (estrelas == 0
				&& nos.path("destructionPercentage").asDouble() > eles.path("destructionPercentage").asDouble());
	}

	private static List<Inscrito> resumo(String claTag, JsonNode dados, List<Guerra> comecadas,
			Map<String, Pessoa> donos) {
		Map<String, Inscrito> inscritos = new LinkedHashMap<>();
		for (JsonNode cla : dados.path("clans")) {
			if (claTag.equals(cla.path("tag").asString())) {
				for (JsonNode m : cla.path("members")) {
					String tag = m.path("tag").asString();
					inscritos.put(tag, new Inscrito(m.path("name").asString(), m.path("townHallLevel").asInt(),
							nomeDoDono(donos, tag), 0, 0, 0, 0, 0));
				}
			}
		}
		// Durante a soma, o último campo guarda a destruição total.
		for (Guerra guerra : comecadas) {
			boolean finalizada = guerra.getEstado().equals("warEnded");
			for (JsonNode m : DadosDaGuerra.de(guerra).nos().path("members")) {
				JsonNode ataque = m.path("attacks").path(0);
				int fez = m.path("attacks").isEmpty() ? 0 : 1;
				inscritos.computeIfPresent(m.path("tag").asString(),
						(tag, i) -> new Inscrito(i.nome, i.cv, i.pessoa, i.dias + 1, i.ataques + fez,
								i.perdidos + (finalizada ? 1 - fez : 0), i.estrelas + ataque.path("stars").asInt(),
								i.destruicaoMedia + ataque.path("destructionPercentage").asInt()));
			}
		}
		return inscritos.values().stream()
				.map(i -> new Inscrito(i.nome, i.cv, i.pessoa, i.dias, i.ataques, i.perdidos, i.estrelas,
						i.ataques == 0 ? 0 : Math.round((float) i.destruicaoMedia / i.ataques)))
				.sorted(Comparator.comparing(Inscrito::estrelas).thenComparing(Inscrito::destruicaoMedia).reversed()
						.thenComparing(Inscrito::nome))
				.toList();
	}

	private static String nomeDoDono(Map<String, Pessoa> donos, String tag) {
		return donos.containsKey(tag) ? donos.get(tag).getNome() : null;
	}
}
