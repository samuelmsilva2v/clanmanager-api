package com.clanmanager.api.controller;

import com.clanmanager.api.domain.GuerraAtual;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.PessoaRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

@RestController
public class GuerraController {

	private final GuerraRepository guerras;
	private final ContaRepository contas;
	private final PessoaRepository pessoas;
	private final Clock relogio;

	public GuerraController(GuerraRepository guerras, ContaRepository contas, PessoaRepository pessoas, Clock relogio) {
		this.guerras = guerras;
		this.contas = contas;
		this.pessoas = pessoas;
		this.relogio = relogio;
	}

	/** A guerra atual ou a última (fora da CWL); 204 enquanto o clã não tiver nenhuma. */
	@GetMapping("/api/guerra")
	public ResponseEntity<GuerraAtual> atual() {
		return guerras.findFirstByNossaTrueAndTemporadaIsNullOrderByInicioDesc()
				.map(g -> ResponseEntity.ok(GuerraAtual.de(g, contas.findByClaTag(g.getClaTag()), pessoas.findAll(), relogio)))
				.orElseGet(() -> ResponseEntity.noContent().build());
	}
}
