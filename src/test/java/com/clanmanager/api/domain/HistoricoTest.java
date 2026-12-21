package com.clanmanager.api.domain;

import com.clanmanager.api.domain.Historico.NaGuerra;
import com.clanmanager.api.domain.Historico.NaLiga;
import com.clanmanager.api.domain.Historico.NaRaide;
import com.clanmanager.api.domain.Historico.NoMes;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.model.Retrato;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HistoricoTest {

	static final Instant FIM = Instant.parse("2027-01-10T12:00:00Z");

	Conta ana = conta("#A", "Ana");

	@Test
	void somaOsAtaquesDaGuerraMesmoQuandoSomosOOponente() {
		Guerra guerra = guerra(null, "warEnded", """
				{'attacksPerMember':2,'clan':{'tag':'#X','name':'Rivais'},'opponent':{'tag':'#CLA','members':[
				{'tag':'#A','attacks':[{'stars':3,'destructionPercentage':100},{'stars':1,'destructionPercentage':51}]}]}}""");
		assertThat(historico(List.of(guerra), List.of(), List.of()).guerras())
				.containsExactly(new NaGuerra("Ana", "Rivais", FIM, true, 2, 2, 4, 76));
	}

	@Test
	void juntaOsDiasDaLigaPorTemporadaEIgnoraAPreparacao() {
		String atacou = "{'clan':{'tag':'#CLA','members':[{'tag':'#A','attacks':[{'stars':2,'destructionPercentage':80}]}]}}";
		String faltou = "{'clan':{'tag':'#CLA','members':[{'tag':'#A'}]}}";
		var liga = historico(List.of(guerra("2027-01", "warEnded", atacou), guerra("2027-01", "warEnded", faltou),
				guerra("2027-01", "preparation", faltou)), List.of(), List.of()).liga();
		assertThat(liga).containsExactly(new NaLiga("Ana", "2027-01", 2, 1, 2, 80));
	}

	@Test
	void quemEstavaNoClaENaoApareceNaRaideFicouNoZero() {
		Raide raide = new Raide();
		raide.setInicio(FIM);
		raide.setFim(FIM.plusSeconds(3 * 86400));
		raide.setDados("{\"members\":[{\"tag\":\"#A\",\"attacks\":6,\"attackLimit\":5,\"bonusAttackLimit\":1,\"capitalResourcesLooted\":900}]}");
		Conta beto = conta("#B", "Beto");
		Conta novato = conta("#C", "Caio");
		novato.setEntrouEm(FIM.plusSeconds(60));
		assertThat(Historico.de(List.of(ana, beto, novato), List.of(), List.of(raide), t -> List.of(), ZoneId.of("UTC")).raides())
				.containsExactly(new NaRaide("Ana", FIM, 6, 6, 900), new NaRaide("Beto", FIM, 0, 5, 0));
	}

	@Test
	void pontosDosJogosVistosNoMesSeguinteContamNaEdicaoCerta() {
		var h = historico(List.of(), List.of(), List.of(retrato("2026-12-21T12:00:00Z", 1000, 50),
				retrato("2026-12-22T09:00:00Z", 1500, 50), retrato("2027-01-02T12:00:00Z", 5000, 80),
				retrato("2027-01-22T09:00:00Z", 5200, 80)));
		assertThat(h.jogos()).containsExactly(new NoMes("Ana", YearMonth.of(2027, 1), 200),
				new NoMes("Ana", YearMonth.of(2026, 12), 4000));
		assertThat(h.doacoes()).containsExactly(new NoMes("Ana", YearMonth.of(2027, 1), 30));
	}

	Historico historico(List<Guerra> guerras, List<Raide> raides, List<Retrato> retratos) {
		return Historico.de(List.of(ana), guerras, raides, t -> retratos, ZoneId.of("America/Sao_Paulo"));
	}

	static Conta conta(String tag, String nome) {
		Conta conta = new Conta();
		conta.setTag(tag);
		conta.setNome(nome);
		conta.setNoCla(true);
		conta.setEntrouEm(Instant.parse("2026-12-01T00:00:00Z"));
		return conta;
	}

	static Guerra guerra(String temporada, String estado, String dados) {
		Guerra guerra = new Guerra();
		guerra.setClaTag("#CLA");
		guerra.setTemporada(temporada);
		guerra.setEstado(estado);
		guerra.setFim(FIM);
		guerra.setDados(dados.replace('\'', '"'));
		return guerra;
	}

	static Retrato retrato(String quando, long jogos, long doacoes) {
		Retrato retrato = new Retrato();
		retrato.setColetadoEm(Instant.parse(quando));
		retrato.setJogosTotal(jogos);
		retrato.setDoacoesTotal(doacoes);
		return retrato;
	}
}
