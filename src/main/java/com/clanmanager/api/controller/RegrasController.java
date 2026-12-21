package com.clanmanager.api.controller;

import com.clanmanager.api.model.Regras;
import com.clanmanager.api.repository.RegrasRepository;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/regras")
public class RegrasController {

	private final RegrasRepository repository;

	public RegrasController(RegrasRepository repository) {
		this.repository = repository;
	}

	@GetMapping
	public Regras ver() {
		return repository.findById(Regras.ID).orElseThrow();
	}

	@PutMapping
	public Regras mudar(@Valid @RequestBody Regras regras) {
		return repository.save(regras);
	}
}
