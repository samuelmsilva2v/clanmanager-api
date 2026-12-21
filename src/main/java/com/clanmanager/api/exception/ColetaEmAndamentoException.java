package com.clanmanager.api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class ColetaEmAndamentoException extends ResponseStatusException {

	public ColetaEmAndamentoException() {
		super(HttpStatus.CONFLICT, "Já existe uma coleta em andamento");
	}
}
