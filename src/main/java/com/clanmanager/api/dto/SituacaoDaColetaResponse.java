package com.clanmanager.api.dto;

import com.clanmanager.api.repository.ColetaRepository.Lacuna;

import java.time.Instant;
import java.util.List;

/** Campos nulos enquanto não houver coleta (ou coleta sem erro). */
public record SituacaoDaColetaResponse(ColetaResponse ultima, Instant ultimaComSucesso, List<Lacuna> lacunas) {
}
