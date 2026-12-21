package com.clanmanager.api.repository;

import com.clanmanager.api.model.Conta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContaRepository extends JpaRepository<Conta, String> {

	List<Conta> findByClaTag(String claTag);

	List<Conta> findByPessoaIdOrderByCvDescNomeAsc(UUID pessoaId);
}
