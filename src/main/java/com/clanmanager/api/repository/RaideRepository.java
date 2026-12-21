package com.clanmanager.api.repository;

import com.clanmanager.api.model.Raide;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RaideRepository extends JpaRepository<Raide, String> {

	boolean existsByFimAfter(Instant instante);

	List<Raide> findByComMembrosTrueOrderByInicioDesc();

	List<Raide> findByFimGreaterThanEqualAndFimLessThan(Instant de, Instant ate);

	Optional<Raide> findFirstByEstadoAndComMembrosTrueOrderByFimDesc(String estado);

	List<Raide> findByClaTagOrderByInicioDesc(String claTag);
}
