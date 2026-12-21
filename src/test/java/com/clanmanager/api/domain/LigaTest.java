package com.clanmanager.api.domain;

import com.clanmanager.api.domain.GuerraAtual.Estado;
import com.clanmanager.api.domain.Liga.Colocado;
import com.clanmanager.api.domain.Liga.Inscrito;
import com.clanmanager.api.model.GrupoCwl;
import com.clanmanager.api.model.Guerra;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LigaTest {

	static final Instant DIA1 = Instant.parse("2027-01-03T08:00:00Z");
	static final long DIA = 86400;

	/** Vencemos o dia 1 no desempate por destruição; no dia 2 estamos em batalha; o dia 3 está em preparação. */
	List<Guerra> guerras = List.of(
			guerra("#W1", 1, "warEnded", lado("#CLA", 5, 90, "{'tag':'#A','attacks':[{'stars':3,'destructionPercentage':100}]},{'tag':'#B'}"),
					lado("#X", 5, 80, "")),
			guerra("#W2", 1, "warEnded", lado("#Y", 9, 100, ""), lado("#Z", 1, 10, "")),
			guerra("#W3", 2, "inWar", lado("#Y", 1, 50, ""),
					lado("#CLA", 2, 40, "{'tag':'#A','attacks':[{'stars':2,'destructionPercentage':61}]},{'tag':'#B'}")),
			guerra("#W5", 3, "preparation", lado("#CLA", 0, 0, "{'tag':'#B','name':'Beto','townhallLevel':15}"),
					lado("#Z", 0, 0, "")));

	@Test
	void noMeioDaTemporadaMostraHojeEAmanha() {
		Liga liga = em(DIA1.plusSeconds(DIA + 60));
		assertThat(liga.dia()).isEqualTo(2);
		assertThat(liga.dias()).isEqualTo(3);
		assertThat(liga.encerrada()).isFalse();
		assertThat(liga.guerra().estado()).isEqualTo(Estado.EM_ANDAMENTO);
		assertThat(liga.guerra().ataquesPorConta()).isEqualTo(1);
		assertThat(liga.guerra().pendentes()).singleElement().extracting(Pendente::restantes).isEqualTo(1);
		assertThat(liga.proxima().dia()).isEqualTo(3);
		assertThat(liga.proxima().contas()).containsExactly(new Liga.Escalado("Beto", 15, null));
	}

	@Test
	void classificacaoSomaOBonusDaVitoriaSoNasEncerradas() {
		assertThat(em(DIA1.plusSeconds(DIA + 60)).classificacao()).containsExactly(new Colocado("Y", false, 20, 75, 1),
				new Colocado("CLA", true, 17, 65, 1), new Colocado("X", false, 5, 80, 0), new Colocado("Z", false, 1, 10, 0));
	}

	@Test
	void resumoIncluiQuemFoiInscritoENaoJogou() {
		assertThat(em(DIA1.plusSeconds(DIA + 60)).resumo()).containsExactly(new Inscrito("Ana", 16, null, 2, 2, 0, 5, 81),
				new Inscrito("Beto", 15, null, 2, 0, 1, 0, 0), new Inscrito("Caio", 14, null, 0, 0, 0, 0, 0));
	}

	@Test
	void antesDaPrimeiraBatalhaMostraAPreparacaoEDepoisDaUltimaEncerra() {
		Liga depois = em(DIA1.plusSeconds(3 * DIA));
		assertThat(depois.encerrada()).isTrue();
		assertThat(depois.proxima()).isNull();
		guerras = List.of(guerra("#W1", 1, "preparation", lado("#CLA", 0, 0, "{'tag':'#A'}"), lado("#X", 0, 0, "")));
		Liga antes = em(DIA1.minusSeconds(60));
		assertThat(antes.guerra().estado()).isEqualTo(Estado.PREPARACAO);
		assertThat(antes.dia()).isEqualTo(1);
		assertThat(antes.proxima()).isNull();
	}

	@Test
	void grupoSemGuerrasSorteadasNaoQuebra() {
		guerras = List.of();
		Liga liga = em(DIA1);
		assertThat(liga.guerra()).isNull();
		assertThat(liga.encerrada()).isFalse();
		assertThat(liga.classificacao()).hasSize(4);
	}

	Liga em(Instant agora) {
		GrupoCwl grupo = new GrupoCwl();
		grupo.setClaTag("#CLA");
		grupo.setTemporada("2027-01");
		grupo.setDados("""
				{'state':'inWar','season':'2027-01','clans':[{'tag':'#CLA','name':'CLA','members':[
				{'tag':'#A','name':'Ana','townHallLevel':16},{'tag':'#B','name':'Beto','townHallLevel':15},
				{'tag':'#C','name':'Caio','townHallLevel':14}]},{'tag':'#X','name':'X'},{'tag':'#Y','name':'Y'},
				{'tag':'#Z','name':'Z'}],'rounds':[{'warTags':['#W1','#W2']},{'warTags':['#W3','#W4']},{'warTags':['#W5','#0']}]}"""
				.replace('\'', '"'));
		return Liga.de(grupo, guerras, List.of(), List.of(), Clock.fixed(agora, ZoneOffset.UTC));
	}

	static Guerra guerra(String id, int dia, String estado, String clan, String opponent) {
		Guerra guerra = HistoricoTest.guerra("2027-01", estado,
				"{'teamSize':15,'clan':%s,'opponent':%s}".formatted(clan, opponent));
		guerra.setId(id);
		guerra.setNossa(guerra.getDados().contains("#CLA"));
		guerra.setInicio(DIA1.plusSeconds((dia - 1) * DIA));
		guerra.setFim(DIA1.plusSeconds(dia * DIA));
		return guerra;
	}

	static String lado(String tag, int estrelas, int destruicao, String membros) {
		return "{'tag':'%s','stars':%d,'destructionPercentage':%d,'members':[%s]}".formatted(tag, estrelas, destruicao, membros);
	}
}
