package com.clanmanager.api.controller;

import com.clanmanager.api.dto.ColetaResponse;
import com.clanmanager.api.dto.SituacaoDaColetaResponse;
import com.clanmanager.api.model.Coleta;
import com.clanmanager.api.repository.ColetaRepository;
import com.clanmanager.api.service.ColetaService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coleta")
public class ColetaController {

	private final ColetaService service;
	private final ColetaRepository repository;

	public ColetaController(ColetaService service, ColetaRepository repository) {
		this.service = service;
		this.repository = repository;
	}

	@GetMapping
	public SituacaoDaColetaResponse situacao() {
		return new SituacaoDaColetaResponse(
				repository.findFirstByOrderByInicioDesc().map(ColetaResponse::de).orElse(null),
				repository.findFirstBySucessoTrueOrderByInicioDesc().map(Coleta::getFim).orElse(null),
				repository.lacunas());
	}

	/** Botão "Atualizar agora". */
	@PostMapping
	public ColetaResponse coletar() {
		return ColetaResponse.de(service.coletar());
	}
}
