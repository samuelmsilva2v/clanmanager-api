package com.clanmanager.api.repository;

import com.clanmanager.api.model.Cla;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaRepository extends JpaRepository<Cla, String> {
}
