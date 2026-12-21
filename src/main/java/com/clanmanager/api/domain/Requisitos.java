package com.clanmanager.api.domain;

import java.util.List;

/** Como uma pessoa foi no mês, para o sorteio do passe. */
public record Requisitos(Requisito guerra, Requisito raide, Requisito jogos, Requisito doacoes, Requisito tempoDeCla) {

	/** IGNORADO = o evento não ocorreu ou não valia para a pessoa. SEM_DADOS = a coleta não viu; quem decide é o líder. */
	public enum Estado {
		CUMPRIDO, NAO_CUMPRIDO, SEM_DADOS, IGNORADO
	}

	public record Requisito(Estado estado, String detalhe) {
	}

	public enum Grupo {
		APTO, DECIDIR, NAO_APTO
	}

	public Grupo grupo() {
		List<Estado> estados = List.of(guerra.estado(), raide.estado(), jogos.estado(), doacoes.estado(),
				tempoDeCla.estado());
		return estados.contains(Estado.NAO_CUMPRIDO) ? Grupo.NAO_APTO
				: estados.contains(Estado.SEM_DADOS) ? Grupo.DECIDIR : Grupo.APTO;
	}
}
