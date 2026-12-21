package com.clanmanager.api.repository;

import com.clanmanager.api.model.Coleta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ColetaRepository extends JpaRepository<Coleta, UUID> {

	Optional<Coleta> findFirstByOrderByInicioDesc();

	Optional<Coleta> findFirstBySucessoTrueOrderByInicioDesc();

	Optional<Coleta> findFirstBySucessoTrueOrderByInicioAsc();

	interface Lacuna {

		Instant getDe();

		Instant getAte();
	}

	/** Mais de um dia sem coleta, nos últimos 60 dias (cobre o mês do sorteio e o anterior). */
	@Query(nativeQuery = true, value = """
			select de, ate from (
			    select lag(fim) over (order by inicio) as de, inicio as ate
			    from coleta where sucesso and inicio > now() - interval '60 days') c
			where ate - de > interval '1 day' order by ate desc""")
	List<Lacuna> lacunas();
}
