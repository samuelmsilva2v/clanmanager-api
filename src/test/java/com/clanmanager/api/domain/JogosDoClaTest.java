package com.clanmanager.api.domain;

import com.clanmanager.api.domain.JogosDoCla.Edicao;
import com.clanmanager.api.domain.JogosDoCla.NaConta;
import com.clanmanager.api.domain.JogosDoCla.Visto;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class JogosDoClaTest {

	@Test
	void semEdicaoAntesDaPrimeiraSoMostraAProxima() {
		JogosDoCla jogos = em("2026-12-21T17:00:00Z", List.of(visto("#A", "2026-12-21T16:00:00Z", 1000)), conta("#A"));
		assertThat(jogos.edicoes()).isEmpty();
		assertThat(jogos.proximoInicio()).isEqualTo("2026-12-22T08:00:00Z");
	}

	@Test
	void somaOsPontosDaEdicaoEMarcaQuemChegouNoMeio() {
		Pessoa ana = new Pessoa();
		ana.setId(UUID.randomUUID());
		ana.setNome("Ana");
		ana.setContaPrincipal("#A");
		Conta mini = conta("#M");
		Conta principal = conta("#A");
		principal.setPessoaId(ana.getId());
		mini.setPessoaId(ana.getId());
		List<Visto> vistos = List.of(visto("#A", "2026-12-21T16:00:00Z", 1000), visto("#M", "2026-12-21T16:00:00Z", 0),
				visto("#A", "2026-12-23T10:00:00Z", 3000), visto("#N", "2026-12-24T10:00:00Z", 500),
				visto("#A", "2026-12-30T10:00:00Z", 5000));
		JogosDoCla jogos = JogosDoCla.de(vistos, List.of(principal, mini, conta("#N")), List.of(ana),
				relogio("2026-12-31T00:00:00Z"));
		assertThat(jogos.edicoes()).singleElement().extracting(Edicao::mes, Edicao::total, Edicao::exigidas, Edicao::cumpriram)
				.containsExactly(YearMonth.of(2026, 12), 4000L, 2L, 1L);
		assertThat(jogos.edicoes().getFirst().contas())
				.extracting(NaConta::tag, NaConta::pontos, NaConta::secundaria, NaConta::parcial)
				.containsExactly(tuple("#M", 0L, true, false), tuple("#N", 0L, false, true), tuple("#A", 4000L, false, false));
	}

	@Test
	void quemSaiuAntesDaEdicaoNaoAparece() {
		Conta saiu = conta("#A");
		saiu.setNoCla(false);
		saiu.setSaiuEm(Instant.parse("2026-12-21T18:00:00Z"));
		JogosDoCla jogos = em("2026-12-23T00:00:00Z", List.of(visto("#A", "2026-12-21T16:00:00Z", 1)), saiu);
		assertThat(jogos.edicoes()).singleElement().satisfies(e -> assertThat(e.contas()).isEmpty());
	}

	static JogosDoCla em(String agora, List<Visto> vistos, Conta... contas) {
		return JogosDoCla.de(vistos, List.of(contas), List.of(), relogio(agora));
	}

	static Clock relogio(String agora) {
		return Clock.fixed(Instant.parse(agora), ZoneOffset.UTC);
	}

	static Visto visto(String tag, String quando, long total) {
		return new Visto(tag, Instant.parse(quando), total);
	}

	static Conta conta(String tag) {
		return HistoricoTest.conta(tag, tag);
	}
}
