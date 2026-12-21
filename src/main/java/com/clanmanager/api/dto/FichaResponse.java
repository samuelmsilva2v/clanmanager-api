package com.clanmanager.api.dto;

import com.clanmanager.api.domain.Historico;

import java.util.List;

public record FichaResponse(PessoaResponse pessoa, List<ObservacaoResponse> observacoes, Historico historico) {
}
