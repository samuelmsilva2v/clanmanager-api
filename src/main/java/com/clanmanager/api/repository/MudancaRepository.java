package com.clanmanager.api.repository;

import com.clanmanager.api.model.Mudanca;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface MudancaRepository extends JpaRepository<Mudanca, UUID> {

	List<Mudanca> findTop500ByClaTagOrderByDetectadaEmDesc(String claTag);
}
