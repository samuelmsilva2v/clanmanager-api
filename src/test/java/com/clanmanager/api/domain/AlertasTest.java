package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Raide;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlertasTest {

	static final Instant COLETA = Instant.parse("2027-01-29T00:00:00Z");
	static final LocalDate HOJE = LocalDate.of(2027, 1, 29);

	Conta conta = HistoricoTest.conta("#F", "Forte");
	Pessoa ana = new Pessoa();
	JogosDoCla jogos = JogosDoCla.de(List.of(new Visto("#F", Instant.parse("2027-01-20T00:00:00Z"), 0)), List.of(conta),
			List.of(), 4000, Clock.fixed(COLETA, ZoneOffset.UTC));

	@Test
	void juntaTudoQuePedeAtencao() {
		Raide raide = AvaliacaoDoMesTest.raide("ended", 6);
		raide.setDados("{\"members\":[{\"tag\":\"#OUTRO\"}]}");
		Alertas alertas = new Alertas(
				AvaliacaoDoMesTest.guerra("warEnded", "{'clan':{'tag':'#CLA','members':[{'tag':'#F'}]}}"), raide, jogos,
				List.of(new Visto("#F", COLETA.minusSeconds(6 * 86400), 1)), COLETA, AvaliacaoDoMesTest.regras());
		assertThat(alertas.de(ana, List.of(conta), HOJE)).containsExactly("Não atacou na última guerra",
				"Não atacou na última raide", "Abaixo do mínimo nos Jogos", "6 dias sem atividade");

		ana.setAusenteAte(HOJE);
		assertThat(alertas.de(ana, List.of(conta), HOJE)).isEmpty();
		ana.setAusenteAte(null);
		conta.setNoCla(false);
		assertThat(alertas.de(ana, List.of(conta), HOJE)).isEmpty();
	}

	@Test
	void semEventosEComAtividadeRecenteNaoAlerta() {
		Alertas alertas = new Alertas(null, null, new JogosDoCla(4000, COLETA, List.of()),
				List.of(new Visto("#F", COLETA.minusSeconds(9 * 86400), 1), new Visto("#F", COLETA.minusSeconds(5 * 86400), 2)),
				COLETA, AvaliacaoDoMesTest.regras());
		assertThat(alertas.de(ana, List.of(conta), HOJE)).isEmpty();
	}
}
