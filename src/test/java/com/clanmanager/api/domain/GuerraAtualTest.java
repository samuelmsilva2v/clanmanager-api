package com.clanmanager.api.domain;

import com.clanmanager.api.domain.GuerraAtual.Ataque;
import com.clanmanager.api.domain.GuerraAtual.Estado;
import com.clanmanager.api.domain.GuerraAtual.Pendente;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class GuerraAtualTest {

	static final Instant INICIO = Instant.parse("2027-01-10T12:00:00Z");
	static final Instant FIM = INICIO.plusSeconds(86400);

	Pessoa ana = new Pessoa();
	List<Conta> contas;

	GuerraAtualTest() {
		ana.setId(UUID.randomUUID());
		ana.setNome("Ana");
		ana.setWhatsapp("5511999999999");
		ana.setAusenteAte(LocalDate.of(2027, 1, 10));
		contas = List.of(conta("#1", ana.getId()), conta("#2", ana.getId()), conta("#3", null), conta("#4", null));
	}

	@Test
	void juntaOsAtaquesQueFaltamPorPessoaESeparaContaSemDono() {
		GuerraAtual atual = em(INICIO.plusSeconds(60), "inWar");
		assertThat(atual.estado()).isEqualTo(Estado.EM_ANDAMENTO);
		assertThat(atual.pendentes()).extracting(Pendente::nome, Pendente::restantes, p -> p.contas().size())
				.containsExactly(tuple("Ana", 3, 2), tuple("SemDono", 2, 1));
		assertThat(atual.pendentes().getFirst().ausenteAte()).isEqualTo("2027-01-10");
		assertThat(atual.pendentes().getLast().pessoaId()).isNull();
	}

	@Test
	void listaOsAtaquesDoMaisRecenteParaOPrimeiro() {
		assertThat(em(INICIO, "inWar").ataques()).containsExactly(new Ataque(5, "Completo", null, 1, "Alvo", 17, 2, 80),
				new Ataque(3, "Completo", null, 1, "Alvo", 17, 1, 50), new Ataque(2, "Forte", "Ana", 1, "Alvo", 17, 3, 100));
	}

	@Test
	void estadoSegueORelogioMesmoSemColetaNova() {
		assertThat(em(INICIO.minusSeconds(1), "preparation").estado()).isEqualTo(Estado.PREPARACAO);
		assertThat(em(INICIO, "preparation").estado()).isEqualTo(Estado.EM_ANDAMENTO);
		assertThat(em(FIM, "inWar")).extracting(GuerraAtual::estado, GuerraAtual::parcial)
				.containsExactly(Estado.ENCERRADA, true);
		assertThat(em(FIM, "warEnded").parcial()).isFalse();
	}

	GuerraAtual em(Instant agora, String estado) {
		Guerra guerra = new Guerra();
		guerra.setClaTag("#CLA");
		guerra.setEstado(estado);
		guerra.setInicio(INICIO);
		guerra.setFim(FIM);
		guerra.setDados("""
				{'teamSize':4,'attacksPerMember':2,'clan':{'tag':'#CLA','name':'Nos','members':[
				{'tag':'#1','name':'Forte','attacks':[{'defenderTag':'#X','order':2,'stars':3,'destructionPercentage':100}]},
				{'tag':'#2','name':'Mini'},{'tag':'#3','name':'SemDono'},
				{'tag':'#4','name':'Completo','attacks':[{'defenderTag':'#X','order':3,'stars':1,'destructionPercentage':50},
				{'defenderTag':'#X','order':5,'stars':2,'destructionPercentage':80}]}]},
				'opponent':{'tag':'#R','name':'Eles','members':[{'tag':'#X','name':'Alvo','mapPosition':1,'townhallLevel':17}]}}"""
				.replace('\'', '"'));
		return GuerraAtual.de(guerra, contas, List.of(ana), Clock.fixed(agora, ZoneOffset.UTC));
	}

	static Conta conta(String tag, UUID pessoaId) {
		Conta conta = new Conta();
		conta.setTag(tag);
		conta.setPessoaId(pessoaId);
		return conta;
	}
}
