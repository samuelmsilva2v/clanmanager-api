package com.clanmanager.api.repository;

import com.clanmanager.api.model.Retrato;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RetratoRepository extends JpaRepository<Retrato, UUID> {

	Optional<Retrato> findFirstByContaTagOrderByColetadoEmDesc(String contaTag);

	List<Retrato> findByContaTagOrderByColetadoEmAsc(String contaTag);
}
