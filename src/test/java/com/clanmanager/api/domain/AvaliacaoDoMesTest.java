package com.clanmanager.api.domain;

import com.clanmanager.api.domain.Requisitos.Estado;
import com.clanmanager.api.domain.Requisitos.Requisito;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.model.Regras;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AvaliacaoDoMesTest {

	static final YearMonth JANEIRO = YearMonth.of(2027, 1);
	static final Instant INICIO = Instant.parse("2027-01-01T00:00:00Z");
	static final Instant CORTE = Instant.parse("2027-01-31T12:00:00Z");

	Instant primeiraColeta = Instant.parse("2026-12-21T00:00:00Z");
	Conta forte = HistoricoTest.conta("#F", "Forte");
	Conta mini = HistoricoTest.conta("#M", "Mini");
	Pessoa ana = new Pessoa();
	List<Guerra> guerras = List.of();
	List<Raide> raides = List.of();
	List<Visto> jogos = List.of();
	List<Visto> doacoes = List.of();

	AvaliacaoDoMesTest() {
		ana.setContaPrincipal("#F");
	}

	@Test
	void guerraExigeTodosOsAtaquesDeTodasAsContasEscaladas() {
		assertThat(avaliar().guerra().estado()).isEqualTo(Estado.IGNORADO);
		String completa = "{'attacksPerMember':2,'clan':{'tag':'#CLA','members':[{'tag':'#F','attacks':[{},{}]}]}}";
		guerras = List.of(guerra("warEnded", completa));
		assertThat(avaliar().guerra()).isEqualTo(new Requisito(Estado.CUMPRIDO, "2 de 2 ataques"));
		// CWL: sem "attacksPerMember", é um ataque; a conta secundária também conta.
		String cwl = "{'clan':{'tag':'#CLA','members':[{'tag':'#M'}]}}";
		guerras = List.of(guerra("warEnded", completa), guerra("inWar", cwl));
		assertThat(avaliar().guerra().estado()).isEqualTo(Estado.SEM_DADOS);
		guerras = List.of(guerra("warEnded", completa), guerra("warEnded", cwl));
		assertThat(avaliar().guerra()).isEqualTo(new Requisito(Estado.NAO_CUMPRIDO, "2 de 3 ataques"));
		guerras = List.of(guerra("warEnded", "{'clan':{'tag':'#CLA','members':[{'tag':'#X'}]}}"));
		assertThat(avaliar().guerra()).isEqualTo(new Requisito(Estado.IGNORADO, "Não foi escalado"));
	}

	@Test
	void raideValeParaAContaPrincipal() {
		raides = List.of(raide("ended", 5));
		assertThat(avaliar().raide()).isEqualTo(new Requisito(Estado.CUMPRIDO, "1 de 1 raides completas"));
		raides = List.of(raide("ended", 5), raide("ended", 4));
		assertThat(avaliar().raide().estado()).isEqualTo(Estado.NAO_CUMPRIDO);
		raides = List.of(raide("ongoing", 4));
		assertThat(avaliar().raide().estado()).isEqualTo(Estado.SEM_DADOS);
		raides = List.of(raide("ended", null));
		assertThat(avaliar().raide().estado()).isEqualTo(Estado.SEM_DADOS);
		forte.setEntrouEm(CORTE);
		assertThat(avaliar().raide().estado()).isEqualTo(Estado.IGNORADO);
	}

	@Test
	void jogosDistinguemFaltaDePontosDeFaltaDeColeta() {
		assertThat(avaliar().jogos().estado()).isEqualTo(Estado.SEM_DADOS);
		Visto antes = new Visto("#F", Instant.parse("2027-01-20T00:00:00Z"), 100);
		jogos = List.of(antes);
		assertThat(avaliar().jogos().estado()).isEqualTo(Estado.IGNORADO);
		jogos = List.of(antes, new Visto("#F", Instant.parse("2027-01-29T00:00:00Z"), 4100));
		assertThat(avaliar().jogos()).isEqualTo(new Requisito(Estado.CUMPRIDO, "4000 de 4000 pontos"));
		jogos = List.of(antes, new Visto("#F", Instant.parse("2027-01-29T00:00:00Z"), 4099));
		assertThat(avaliar().jogos().estado()).isEqualTo(Estado.NAO_CUMPRIDO);
		// Primeira coleta no meio da edição: pode ter pontuado antes.
		jogos = List.of(new Visto("#F", Instant.parse("2027-01-24T00:00:00Z"), 0),
				new Visto("#F", Instant.parse("2027-01-29T00:00:00Z"), 1000));
		assertThat(avaliar().jogos().estado()).isEqualTo(Estado.SEM_DADOS);
	}

	@Test
	void doacoesSomamAsContasDesdeOComecoDoMes() {
		doacoes = List.of(new Visto("#F", primeiraColeta, 1000), new Visto("#F", INICIO.minusSeconds(60), 1050),
				new Visto("#M", INICIO, 10), new Visto("#F", INICIO.plusSeconds(60), 1120), new Visto("#M", CORTE, 40),
				new Visto("#F", CORTE.plusSeconds(1), 9999));
		assertThat(avaliar().doacoes()).isEqualTo(new Requisito(Estado.CUMPRIDO, "100 de 100 doações"));
		doacoes = List.of(new Visto("#F", INICIO, 0));
		assertThat(avaliar().doacoes().estado()).isEqualTo(Estado.NAO_CUMPRIDO);
		primeiraColeta = INICIO.plusSeconds(60);
		assertThat(avaliar().doacoes().estado()).isEqualTo(Estado.SEM_DADOS);
	}

	@Test
	void tempoDeClaNaoReprovaQuemJaEstavaNaPrimeiraColeta() {
		assertThat(avaliar().tempoDeCla().estado()).isEqualTo(Estado.CUMPRIDO);
		forte.setEntrouEm(CORTE.minusSeconds(86400));
		mini.setEntrouEm(CORTE.minusSeconds(86400));
		assertThat(avaliar().tempoDeCla()).isEqualTo(new Requisito(Estado.NAO_CUMPRIDO, "1 de 15 dias"));
		primeiraColeta = CORTE;
		assertThat(avaliar().tempoDeCla().estado()).isEqualTo(Estado.SEM_DADOS);
	}

	@Test
	void grupoSegueOPiorRequisito() {
		assertThat(avaliar().grupo()).isEqualTo(Requisitos.Grupo.NAO_APTO);
		doacoes = List.of(new Visto("#F", INICIO, 0), new Visto("#F", CORTE, 100));
		assertThat(avaliar().grupo()).isEqualTo(Requisitos.Grupo.DECIDIR);
		jogos = List.of(new Visto("#F", INICIO, 0));
		assertThat(avaliar().grupo()).isEqualTo(Requisitos.Grupo.APTO);
	}

	Requisitos avaliar() {
		List<Conta> contas = List.of(mini, forte);
		return new AvaliacaoDoMes(JANEIRO, INICIO, CORTE, regras(), guerras, raides,
				JogosDoCla.de(jogos, contas, List.of(), 4000, Clock.fixed(CORTE, ZoneOffset.UTC)), doacoes, primeiraColeta)
				.avaliar(ana, contas);
	}

	static Regras regras() {
		Regras regras = new Regras();
		regras.setJogosMinimo(4000);
		regras.setAtaquesNaRaide(5);
		regras.setDoacoesNoMes(100);
		regras.setDiasNoCla(15);
		regras.setDiasSemAtividade(5);
		return regras;
	}

	static Guerra guerra(String estado, String dados) {
		return HistoricoTest.guerra(null, estado, dados);
	}

	static Raide raide(String estado, Integer ataques) {
		Raide raide = new Raide();
		raide.setEstado(estado);
		raide.setInicio(Instant.parse("2027-01-08T07:00:00Z"));
		raide.setFim(Instant.parse("2027-01-11T07:00:00Z"));
		raide.setComMembros(ataques != null);
		raide.setDados(ataques == null ? "{}" : "{\"members\":[{\"tag\":\"#F\",\"attacks\":%d}]}".formatted(ataques));
		return raide;
	}
}
