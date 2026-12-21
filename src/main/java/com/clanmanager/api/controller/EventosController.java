package com.clanmanager.api.controller;

import com.clanmanager.api.domain.Capital;
import com.clanmanager.api.domain.JogosDoCla;
import com.clanmanager.api.model.Regras;
import com.clanmanager.api.repository.ClaRepository;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.PessoaRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.repository.RegrasRepository;
import com.clanmanager.api.repository.RetratoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;

@RestController
public class EventosController {

	private final ClaRepository clas;
	private final RaideRepository raides;
	private final RetratoRepository retratos;
	private final ContaRepository contas;
	private final PessoaRepository pessoas;
	private final RegrasRepository regras;
	private final Clock relogio;
	private final String claTag;

	public EventosController(ClaRepository clas, RaideRepository raides, RetratoRepository retratos,
			ContaRepository contas, PessoaRepository pessoas, RegrasRepository regras, Clock relogio,
			@Value("${clanmanager.clash.cla}") String claTag) {
		this.clas = clas;
		this.raides = raides;
		this.retratos = retratos;
		this.contas = contas;
		this.pessoas = pessoas;
		this.regras = regras;
		this.relogio = relogio;
		this.claTag = claTag;
	}

	/** 204 antes da primeira coleta. */
	@GetMapping("/api/capital")
	public ResponseEntity<Capital> capital() {
		return clas.findById(claTag)
				.map(c -> ResponseEntity.ok(Capital.de(c, raides.findByClaTagOrderByInicioDesc(claTag),
						contas.findByClaTag(claTag), pessoas.findAll(), relogio)))
				.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping("/api/jogos")
	public JogosDoCla jogos() {
		return JogosDoCla.de(retratos.totaisDosJogos(), contas.findByClaTag(claTag), pessoas.findAll(),
				regras.findById(Regras.ID).orElseThrow().getJogosMinimo(), relogio);
	}
}
