package com.clanmanager.api.dto;

import com.clanmanager.api.domain.Requisitos;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** "realizados" traz todos, do mais recente para o mais antigo; em cada mês vale o primeiro. */
public record SorteioResponse(String mes, LocalDate aPartirDe, boolean liberado, long contasSemDono,
		List<Candidato> candidatos, List<Realizado> realizados) {

	/** "impedimento" tira a pessoa do sorteio sem opção de incluir; "ajuste" é a decisão do líder. */
	public record Candidato(UUID pessoaId, String nome, boolean participa, Requisitos.Grupo grupo, String impedimento,
			Ajuste ajuste, Requisitos requisitos) {
	}

	public record Ajuste(boolean incluir, String motivo) {
	}

	public record Realizado(String mes, Instant realizadoEm, String motivo, String vencedor, List<String> participantes) {
	}
}
