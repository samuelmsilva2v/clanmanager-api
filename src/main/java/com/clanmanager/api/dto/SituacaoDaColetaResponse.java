package com.clanmanager.api.dto;

import java.time.Instant;

/** Campos nulos enquanto não houver coleta (ou coleta sem erro). */
public record SituacaoDaColetaResponse(ColetaResponse ultima, Instant ultimaComSucesso) {
}
