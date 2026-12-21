package com.clanmanager.api.dto;

import com.clanmanager.api.model.Observacao;

import java.time.Instant;
import java.util.UUID;

public record ObservacaoResponse(UUID id, Instant criadaEm, String texto) {

	public static ObservacaoResponse de(Observacao o) {
		return new ObservacaoResponse(o.getId(), o.getCriadaEm(), o.getTexto());
	}
}
