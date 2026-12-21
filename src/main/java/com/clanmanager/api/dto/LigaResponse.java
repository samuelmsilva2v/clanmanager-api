package com.clanmanager.api.dto;

import com.clanmanager.api.domain.Liga;

import java.util.List;

/** "nome" é a liga do clã hoje, em inglês; as temporadas vão da mais recente para a mais antiga. */
public record LigaResponse(String nome, List<Liga> temporadas) {
}
