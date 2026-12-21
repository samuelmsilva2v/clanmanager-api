package com.clanmanager.api.controller;

import com.clanmanager.api.dto.FichaResponse;
import com.clanmanager.api.dto.MembrosResponse;
import com.clanmanager.api.dto.ObservacaoRequest;
import com.clanmanager.api.dto.PessoaRequest;
import com.clanmanager.api.dto.PessoaResponse;
import com.clanmanager.api.dto.TagRequest;
import com.clanmanager.api.service.PessoaService;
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

import java.util.UUID;

@RestController
@RequestMapping("/api/pessoas")
public class PessoaController {

	private final PessoaService service;

	public PessoaController(PessoaService service) {
		this.service = service;
	}

	@GetMapping
	public MembrosResponse listar() {
		return service.listar();
	}

	@GetMapping("/{id}")
	public FichaResponse ficha(@PathVariable UUID id) {
		return service.ficha(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public PessoaResponse criar(@Valid @RequestBody PessoaRequest request) {
		return service.criar(request);
	}

	@PutMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void editar(@PathVariable UUID id, @Valid @RequestBody PessoaRequest request) {
		service.editar(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void apagar(@PathVariable UUID id) {
		service.apagar(id);
	}

	@PostMapping("/{id}/contas")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void vincular(@PathVariable UUID id, @Valid @RequestBody TagRequest request) {
		service.vincular(id, request.tag());
	}

	@DeleteMapping("/{id}/contas/{tag}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void desvincular(@PathVariable UUID id, @PathVariable String tag) {
		service.desvincular(id, tag);
	}

	@PutMapping("/{id}/conta-principal")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void tornarPrincipal(@PathVariable UUID id, @Valid @RequestBody TagRequest request) {
		service.tornarPrincipal(id, request.tag());
	}

	@PostMapping("/{id}/observacoes")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void anotar(@PathVariable UUID id, @Valid @RequestBody ObservacaoRequest request) {
		service.anotar(id, request.texto());
	}
}
