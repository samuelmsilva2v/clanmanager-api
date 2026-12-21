package com.clanmanager.api.controller;

import com.clanmanager.api.dto.AjusteRequest;
import com.clanmanager.api.dto.SorteioRequest;
import com.clanmanager.api.dto.SorteioResponse;
import com.clanmanager.api.service.SorteioService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.UUID;

/** O mês vai no formato AAAA-MM. */
@RestController
@RequestMapping("/api/sorteios/{mes}")
public class SorteioController {

	private final SorteioService service;

	public SorteioController(SorteioService service) {
		this.service = service;
	}

	@GetMapping
	public SorteioResponse ver(@PathVariable YearMonth mes) {
		return service.ver(mes);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void sortear(@PathVariable YearMonth mes, @Valid @RequestBody SorteioRequest request) {
		service.sortear(mes, request.motivo());
	}

	@PutMapping("/ajustes/{pessoaId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void ajustar(@PathVariable YearMonth mes, @PathVariable UUID pessoaId, @Valid @RequestBody AjusteRequest request) {
		service.ajustar(mes, pessoaId, request);
	}

	@DeleteMapping("/ajustes/{pessoaId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void desfazerAjuste(@PathVariable YearMonth mes, @PathVariable UUID pessoaId) {
		service.desfazerAjuste(mes, pessoaId);
	}
}
