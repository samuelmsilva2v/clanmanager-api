package com.clanmanager.api.repository;

import com.clanmanager.api.model.GrupoCwl;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GrupoCwlRepository extends JpaRepository<GrupoCwl, String> {

	List<GrupoCwl> findByClaTagOrderByTemporadaDesc(String claTag);
}
