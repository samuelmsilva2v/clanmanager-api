package com.clanmanager.api.domain;

import com.clanmanager.api.domain.Capital.Participante;
import com.clanmanager.api.model.Cla;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Raide;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class CapitalTest {

	static final Instant INICIO = Instant.parse("2027-01-08T07:00:00Z");
	static final Instant FIM = Instant.parse("2027-01-11T07:00:00Z");
	static final String MEMBROS = """
			'members':[{'tag':'#A','name':'Ana','attacks':6,'attackLimit':5,'bonusAttackLimit':1,'capitalResourcesLooted':900},
			{'tag':'#B','name':'Beto','attacks':2,'attackLimit':5,'bonusAttackLimit':0,'capitalResourcesLooted':100},
			{'tag':'#X','name':'Saiu','attacks':1,'attackLimit':5,'bonusAttackLimit':0,'capitalResourcesLooted':950}],""";

	Conta novato = HistoricoTest.conta("#N", "Novato");
	List<Conta> contas = List.of(HistoricoTest.conta("#A", "Ana"), HistoricoTest.conta("#B", "Beto"),
			HistoricoTest.conta("#C", "Caio"), novato);

	CapitalTest() {
		novato.setEntrouEm(INICIO.plusSeconds(60));
	}

	@Test
	void raideAbertaCobraTodosQueEstaoNoCla() {
		Capital capital = em(INICIO.plusSeconds(3600), raide("ongoing", MEMBROS));
		assertThat(capital.pendentes()).extracting(Pendente::nome, Pendente::feitos, Pendente::restantes)
				.containsExactly(tuple("Caio", 0, 5), tuple("Novato", 0, 5), tuple("Beto", 2, 3));
		assertThat(capital.raides().getFirst().medalhas()).isNull();
		assertThat(capital.raides().getFirst().participantes()).extracting(Participante::conta, Participante::exMembro)
				.containsExactly(tuple("Saiu", true), tuple("Ana", false), tuple("Beto", false));
	}

	@Test
	void raideEncerradaNaoAcusaQuemEntrouNoMeio() {
		Capital capital = em(FIM.plusSeconds(60), raide("ended", MEMBROS));
		assertThat(capital.pendentes()).extracting(Pendente::nome).containsExactly("Caio", "Beto");
		assertThat(capital.raides().getFirst().medalhas()).isEqualTo(198 * 6 + 233);
		assertThat(em(FIM, raide("ongoing", MEMBROS)).raides().getFirst().parcial()).isTrue();
	}

	@Test
	void raideAntigaSemParticipantesNaoAcusaNinguem() {
		Capital capital = em(FIM.plusSeconds(60), raide("ended", ""));
		assertThat(capital.pendentes()).isEmpty();
		assertThat(capital.raides().getFirst().participantes()).isNull();
	}

	@Test
	void claNovoNaoTemDistritosNemRaides() {
		Cla cla = new Cla();
		cla.setDados("{\"clanCapital\":{\"clanGoldSinkTotal\":0},\"capitalLeague\":{\"name\":\"Unranked\"}}");
		Capital capital = Capital.de(cla, List.of(), contas, List.of(), Clock.systemUTC());
		assertThat(capital).isEqualTo(new Capital("Unranked", 0, List.of(), List.of(), List.of()));
	}

	Capital em(Instant agora, Raide raide) {
		Cla cla = new Cla();
		cla.setDados("{\"clanCapital\":{\"districts\":[{\"id\":70000000,\"name\":\"Capital Peak\",\"districtHallLevel\":3}]}}");
		return Capital.de(cla, List.of(raide), contas, List.of(), Clock.fixed(agora, ZoneOffset.UTC));
	}

	static Raide raide(String estado, String membros) {
		Raide raide = new Raide();
		raide.setEstado(estado);
		raide.setInicio(INICIO);
		raide.setFim(FIM);
		raide.setComMembros(!membros.isEmpty());
		raide.setDados("{%s'capitalTotalLoot':1950,'totalAttacks':9,'offensiveReward':198,'defensiveReward':233}"
				.formatted(membros).replace('\'', '"'));
		return raide;
	}
}
