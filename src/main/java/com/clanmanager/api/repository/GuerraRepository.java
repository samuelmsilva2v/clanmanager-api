package com.clanmanager.api.repository;

import com.clanmanager.api.model.Guerra;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface GuerraRepository extends JpaRepository<Guerra, String> {

	boolean existsByFimAfter(Instant instante);

	List<Guerra> findByNossaTrueOrderByFimDesc();
}
