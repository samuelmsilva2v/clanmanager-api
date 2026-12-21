package com.clanmanager.api.dto;

import com.clanmanager.api.model.Coleta;

import java.time.Instant;
import java.util.List;

public record ColetaResponse(Instant inicio, Instant fim, boolean sucesso, List<String> erros) {

	public static ColetaResponse de(Coleta coleta) {
		return new ColetaResponse(coleta.getInicio(), coleta.getFim(), coleta.isSucesso(),
				coleta.getErros() == null ? List.of() : coleta.getErros().lines().toList());
	}
}
