package com.clanmanager.api.repository;

import com.clanmanager.api.model.Sorteio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SorteioRepository extends JpaRepository<Sorteio, UUID> {

	/** O que vale em cada mês vem primeiro. */
	List<Sorteio> findByClaTagOrderByMesDescOrdemDesc(String claTag);
}
