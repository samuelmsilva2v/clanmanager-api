package com.clanmanager.api.repository;

import com.clanmanager.api.model.Coleta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ColetaRepository extends JpaRepository<Coleta, UUID> {

	Optional<Coleta> findFirstByOrderByInicioDesc();

	Optional<Coleta> findFirstBySucessoTrueOrderByInicioDesc();
}
