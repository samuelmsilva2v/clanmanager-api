package com.clanmanager.api.controller;

import com.clanmanager.api.dto.ClaResponse;
import com.clanmanager.api.repository.ClaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class ClaController {

	private final ClaRepository repository;
	private final String claTag;

	public ClaController(ClaRepository repository, @Value("${clanmanager.clash.cla}") String claTag) {
		this.repository = repository;
		this.claTag = claTag;
	}

	@GetMapping("/api/cla")
	public ClaResponse cla() {
		return new ClaResponse(claTag, repository.findById(claTag)
				.map(c -> JsonMapper.shared().readTree(c.getDados()).path("name").asString(null)).orElse(null));
	}
}
