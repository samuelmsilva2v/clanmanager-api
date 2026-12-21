package com.clanmanager.api.job;

import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.service.ColetaService;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ColetaAgendadaTest {

	ColetaService coleta = mock();
	GuerraRepository guerras = mock();
	RaideRepository raides = mock();
	Clock relogio = mock();
	Instant inicio = Instant.parse("2026-12-21T12:00:00Z");
	ColetaAgendada job = new ColetaAgendada(coleta, guerras, raides, relogio);

	@Test
	void semEventoColetaAoLigarEDeHoraEmHora() {
		passados(0, 1);
		passados(59, 1);
		passados(60, 2);
	}

	@Test
	void comEventoColetaACadaDezMinutos() {
		when(raides.existsByFimAfter(any())).thenReturn(true);
		passados(0, 1);
		passados(9, 1);
		passados(10, 2);
	}

	void passados(int minutos, int coletas) {
		when(relogio.instant()).thenReturn(inicio.plus(Duration.ofMinutes(minutos)));
		job.coletarSeForHora();
		verify(coleta, times(coletas)).coletar();
	}
}
