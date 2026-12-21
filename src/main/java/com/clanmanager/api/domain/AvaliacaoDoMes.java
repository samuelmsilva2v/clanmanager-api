package com.clanmanager.api.domain;

import com.clanmanager.api.domain.Requisitos.Estado;
import com.clanmanager.api.domain.Requisitos.Requisito;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.model.Regras;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Avalia cada pessoa nos requisitos do sorteio de um mês. */
public class AvaliacaoDoMes {

	private record GuerraDoMes(DadosDaGuerra lados, int limite, boolean finalizada) {
	}

	private final YearMonth mes;
	private final Instant inicio;
	private final Instant corte;
	private final Regras regras;
	private final List<GuerraDoMes> guerras;
	private final List<Raide> raides;
	private final JogosDoCla.Edicao jogos;
	private final Map<String, List<Visto>> doacoes;
	private final Instant primeiraColeta;

	/**
	 * Guerras (com a CWL) e raides são as que terminaram entre "inicio" e "corte", que é o fim do mês ou agora.
	 * "doacoes" vem em ordem de tempo.
	 */
	public AvaliacaoDoMes(YearMonth mes, Instant inicio, Instant corte, Regras regras, List<Guerra> guerras,
			List<Raide> raides, JogosDoCla jogos, List<Visto> doacoes, Instant primeiraColeta) {
		this.mes = mes;
		this.inicio = inicio;
		this.corte = corte;
		this.regras = regras;
		this.guerras = guerras.stream().map(g -> {
			DadosDaGuerra lados = DadosDaGuerra.de(g);
			// A CWL não traz "attacksPerMember": é um ataque por dia.
			return new GuerraDoMes(lados, Math.max(1, lados.dados().path("attacksPerMember").asInt()),
					g.getEstado().equals("warEnded"));
		}).toList();
		this.raides = raides;
		this.jogos = jogos.edicoes().stream().filter(e -> e.mes().equals(mes)).findFirst().orElse(null);
		this.doacoes = doacoes.stream().collect(Collectors.groupingBy(Visto::contaTag));
		this.primeiraColeta = primeiraColeta;
	}

	/** "noCla" são as contas da pessoa que estão no clã; ao menos uma. */
	public Requisitos avaliar(Pessoa pessoa, List<Conta> noCla) {
		Conta avaliada = Alertas.contaAvaliada(pessoa, noCla);
		return new Requisitos(guerra(noCla), raide(avaliada), jogos(avaliada), doacoes(noCla), tempoDeCla(noCla));
	}

	private Requisito guerra(List<Conta> contas) {
		if (guerras.isEmpty()) {
			return new Requisito(Estado.IGNORADO, "Nenhuma guerra registrada no mês");
		}
		int feitos = 0;
		int limite = 0;
		boolean faltou = false;
		boolean semDados = false;
		for (GuerraDoMes guerra : guerras) {
			for (Conta conta : contas) {
				JsonNode membro = Historico.buscar(guerra.lados().nos().path("members"), conta.getTag());
				if (membro == null) {
					continue;
				}
				int ataques = membro.path("attacks").size();
				feitos += ataques;
				limite += guerra.limite();
				if (ataques < guerra.limite()) {
					faltou |= guerra.finalizada();
					semDados |= !guerra.finalizada();
				}
			}
		}
		return limite == 0 ? new Requisito(Estado.IGNORADO, "Não foi escalado")
				: new Requisito(estado(faltou, semDados), feitos + " de " + limite + " ataques");
	}

	private Requisito raide(Conta conta) {
		if (raides.isEmpty()) {
			return new Requisito(Estado.IGNORADO, "Nenhuma raide registrada no mês");
		}
		int avaliadas = 0;
		int completas = 0;
		boolean faltou = false;
		boolean semDados = false;
		for (Raide raide : raides) {
			JsonNode membro = Historico.buscar(JsonMapper.shared().readTree(raide.getDados()).path("members"), conta.getTag());
			if (membro == null && !Historico.estavaNoCla(conta, raide)) {
				continue;
			}
			avaliadas++;
			if (membro != null && membro.path("attacks").asInt() >= regras.getAtaquesNaRaide()) {
				completas++;
			}
			else {
				boolean completa = raide.getEstado().equals("ended") && raide.isComMembros();
				faltou |= completa;
				semDados |= !completa;
			}
		}
		return avaliadas == 0 ? new Requisito(Estado.IGNORADO, "Não estava no clã nas raides")
				: new Requisito(estado(faltou, semDados), completas + " de " + avaliadas + " raides completas");
	}

	private Requisito jogos(Conta conta) {
		if (jogos == null) {
			return new Requisito(Estado.SEM_DADOS,
					corte.isAfter(JogosDoCla.inicio(mes)) ? "Sem coleta na época dos Jogos" : "Ainda não começaram");
		}
		if (jogos.total() == 0 && !jogos.fim().isAfter(corte)) {
			return new Requisito(Estado.IGNORADO, "Ninguém do clã pontuou no mês");
		}
		return jogos.contas().stream().filter(c -> c.tag().equals(conta.getTag())).findFirst()
				.map(c -> new Requisito(c.pontos() >= regras.getJogosMinimo() ? Estado.CUMPRIDO : estado(!c.parcial(), true),
						c.pontos() + " de " + regras.getJogosMinimo() + " pontos"))
				.orElseGet(() -> new Requisito(Estado.NAO_CUMPRIDO, "Não participou"));
	}

	private Requisito doacoes(List<Conta> contas) {
		long soma = 0;
		for (Conta conta : contas) {
			List<Visto> vistos = doacoes.getOrDefault(conta.getTag(), List.of()).stream()
					.filter(v -> !v.em().isAfter(corte)).toList();
			if (!vistos.isEmpty()) {
				Visto base = vistos.stream().filter(v -> !v.em().isAfter(inicio)).reduce((a, b) -> b).orElse(vistos.getFirst());
				soma += vistos.getLast().total() - base.total();
			}
		}
		// Sem coleta no começo do mês, o que foi doado antes dela não aparece.
		return new Requisito(soma >= regras.getDoacoesNoMes() ? Estado.CUMPRIDO
				: estado(!primeiraColeta.isAfter(inicio), true), soma + " de " + regras.getDoacoesNoMes() + " doações");
	}

	private Requisito tempoDeCla(List<Conta> contas) {
		Instant entrou = contas.stream().map(Conta::getEntrouEm).min(Instant::compareTo).orElseThrow();
		long dias = Math.max(0, Duration.between(entrou, corte).toDays());
		// Quem já estava na primeira coleta entrou antes dela, não se sabe quando.
		return new Requisito(dias >= regras.getDiasNoCla() ? Estado.CUMPRIDO : estado(entrou.isAfter(primeiraColeta), true),
				dias + " de " + regras.getDiasNoCla() + " dias");
	}

	private static Estado estado(boolean faltou, boolean semDados) {
		return faltou ? Estado.NAO_CUMPRIDO : semDados ? Estado.SEM_DADOS : Estado.CUMPRIDO;
	}
}
