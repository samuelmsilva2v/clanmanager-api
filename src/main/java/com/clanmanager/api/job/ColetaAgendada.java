package com.clanmanager.api.job;

import com.clanmanager.api.exception.ColetaEmAndamentoException;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.service.ColetaService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
@ConditionalOnProperty(name = "clanmanager.coleta.automatica", matchIfMissing = true)
public class ColetaAgendada {

	static final Duration COM_EVENTO = Duration.ofMinutes(10);
	static final Duration SEM_EVENTO = Duration.ofHours(1);

	private final ColetaService coleta;
	private final GuerraRepository guerras;
	private final RaideRepository raides;
	private final Clock relogio;
	private Instant ultima = Instant.EPOCH;

	public ColetaAgendada(ColetaService coleta, GuerraRepository guerras, RaideRepository raides, Clock relogio) {
		this.coleta = coleta;
		this.guerras = guerras;
		this.raides = raides;
		this.relogio = relogio;
	}

	/** Coleta ao ligar o app; depois, a cada 10 minutos com guerra ou raide e a cada hora sem. */
	@Scheduled(fixedDelayString = "PT1M")
	void coletarSeForHora() {
		Instant agora = Instant.now(relogio);
		if (agora.isBefore(ultima.plus(intervalo(agora)))) {
			return;
		}
		ultima = agora;
		try {
			coleta.coletar();
		}
		catch (ColetaEmAndamentoException e) {
			// O botão "Atualizar agora" chegou antes: os dados já estão sendo renovados.
		}
	}

	private Duration intervalo(Instant agora) {
		// A folga garante uma coleta logo após o fim, antes que outra guerra apague o resultado da API.
		Instant comFolga = agora.minus(COM_EVENTO.multipliedBy(2));
		return guerras.existsByFimAfter(comFolga) || raides.existsByFimAfter(comFolga) ? COM_EVENTO : SEM_EVENTO;
	}
}
