package com.clanmanager.api.repository;

import com.clanmanager.api.model.Guerra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface GuerraRepository extends JpaRepository<Guerra, String> {

	boolean existsByFimAfter(Instant instante);

	List<Guerra> findByNossaTrueOrderByFimDesc();

	List<Guerra> findByTemporadaIsNotNullOrderByInicioAsc();

	List<Guerra> findByNossaTrueAndFimGreaterThanEqualAndFimLessThan(Instant de, Instant ate);

	Optional<Guerra> findFirstByNossaTrueAndEstadoOrderByFimDesc(String estado);

	Optional<Guerra> findFirstByNossaTrueAndTemporadaIsNullOrderByInicioDesc();
}
