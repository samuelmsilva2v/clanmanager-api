package com.clanmanager.api.service;

import com.clanmanager.api.domain.Alertas;
import com.clanmanager.api.domain.JogosDoCla;
import com.clanmanager.api.model.Coleta;
import com.clanmanager.api.model.Regras;
import com.clanmanager.api.repository.ColetaRepository;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.PessoaRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.repository.RegrasRepository;
import com.clanmanager.api.repository.RetratoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class AlertasService {

	private final GuerraRepository guerras;
	private final RaideRepository raides;
	private final RetratoRepository retratos;
	private final ContaRepository contas;
	private final PessoaRepository pessoas;
	private final ColetaRepository coletas;
	private final RegrasRepository regras;
	private final Clock relogio;
	private final String claTag;

	public AlertasService(GuerraRepository guerras, RaideRepository raides, RetratoRepository retratos,
			ContaRepository contas, PessoaRepository pessoas, ColetaRepository coletas, RegrasRepository regras,
			Clock relogio, @Value("${clanmanager.clash.cla}") String claTag) {
		this.guerras = guerras;
		this.raides = raides;
		this.retratos = retratos;
		this.contas = contas;
		this.pessoas = pessoas;
		this.coletas = coletas;
		this.regras = regras;
		this.relogio = relogio;
		this.claTag = claTag;
	}

	/** Nulo antes da primeira coleta sem erro. */
	public Alertas atuais() {
		Regras vigentes = regras.findById(Regras.ID).orElseThrow();
		return coletas.findFirstBySucessoTrueOrderByInicioDesc().map(Coleta::getFim)
				.map(ultima -> new Alertas(guerras.findFirstByNossaTrueAndEstadoOrderByFimDesc("warEnded").orElse(null),
						raides.findFirstByEstadoAndComMembrosTrueOrderByFimDesc("ended").orElse(null),
						JogosDoCla.de(retratos.totaisDosJogos(), contas.findByClaTag(claTag), pessoas.findAll(),
								vigentes.getJogosMinimo(), relogio),
						retratos.progressos(), ultima, vigentes))
				.orElse(null);
	}
}
