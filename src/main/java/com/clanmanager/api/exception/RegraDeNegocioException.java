package com.clanmanager.api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class RegraDeNegocioException extends ResponseStatusException {

	public RegraDeNegocioException(String mensagem) {
		super(HttpStatus.UNPROCESSABLE_CONTENT, mensagem);
	}
}
