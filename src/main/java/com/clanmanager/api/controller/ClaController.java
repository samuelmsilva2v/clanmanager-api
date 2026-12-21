package com.clanmanager.api.controller;

import com.clanmanager.api.domain.Liga;
import com.clanmanager.api.dto.ClaResponse;
import com.clanmanager.api.dto.ContaResponse;
import com.clanmanager.api.dto.LigaResponse;
import com.clanmanager.api.dto.MudancaResponse;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.repository.ClaRepository;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.GrupoCwlRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.MudancaRepository;
import com.clanmanager.api.repository.PessoaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
public class ClaController {

	private final ClaRepository repository;
	private final ContaRepository contas;
	private final PessoaRepository pessoas;
	private final MudancaRepository mudancas;
	private final GrupoCwlRepository grupos;
	private final GuerraRepository guerras;
	private final Clock relogio;
	private final String claTag;

	public ClaController(ClaRepository repository, ContaRepository contas, PessoaRepository pessoas,
			MudancaRepository mudancas, GrupoCwlRepository grupos, GuerraRepository guerras, Clock relogio,
			@Value("${clanmanager.clash.cla}") String claTag) {
		this.repository = repository;
		this.contas = contas;
		this.pessoas = pessoas;
		this.mudancas = mudancas;
		this.grupos = grupos;
		this.guerras = guerras;
		this.relogio = relogio;
		this.claTag = claTag;
	}

	@GetMapping("/api/cla")
	public ClaResponse cla() {
		return new ClaResponse(claTag, dadosDoCla().path("name").asString(null));
	}

	/** As 500 mais recentes: anos de histórico num clã de 50 contas. */
	@GetMapping("/api/mudancas")
	public List<MudancaResponse> mudancas() {
		Map<String, Conta> porTag = contas.findByClaTag(claTag).stream()
				.collect(Collectors.toMap(Conta::getTag, Function.identity()));
		Map<UUID, String> nomes = pessoas.findAll().stream().collect(Collectors.toMap(Pessoa::getId, Pessoa::getNome));
		return mudancas.findTop500ByClaTagOrderByDetectadaEmDesc(claTag).stream().map(m -> {
			Conta conta = porTag.get(m.getContaTag());
			return new MudancaResponse(m.getId(), m.getTipo(), m.getDetectadaEm(), ContaResponse.de(conta),
					conta.getPessoaId(), conta.getPessoaId() == null ? null : nomes.get(conta.getPessoaId()), m.getDe(),
					m.getPara());
		}).toList();
	}

	@GetMapping("/api/liga")
	public LigaResponse liga() {
		Map<String, List<Guerra>> porTemporada = guerras.findByTemporadaIsNotNullOrderByInicioAsc().stream()
				.collect(Collectors.groupingBy(Guerra::getTemporada));
		List<Conta> todas = contas.findByClaTag(claTag);
		List<Pessoa> cadastradas = pessoas.findAll();
		return new LigaResponse(dadosDoCla().path("warLeague").path("name").asString(null),
				grupos.findByClaTagOrderByTemporadaDesc(claTag).stream()
						.map(g -> Liga.de(g, porTemporada.getOrDefault(g.getTemporada(), List.of()), todas, cadastradas, relogio))
						.toList());
	}

	private JsonNode dadosDoCla() {
		return repository.findById(claTag).map(c -> JsonMapper.shared().readTree(c.getDados()))
				.orElseGet(JsonMapper.shared()::createObjectNode);
	}
}
