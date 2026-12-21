package com.clanmanager.api.dto;

import com.clanmanager.api.model.TipoMudanca;

import java.time.Instant;
import java.util.UUID;

/** "conta" vem como está hoje; "de" e "para" são cargos ou nomes, conforme o tipo. */
public record MudancaResponse(UUID id, TipoMudanca tipo, Instant detectadaEm, ContaResponse conta, UUID pessoaId,
		String pessoa, String de, String para) {
}
