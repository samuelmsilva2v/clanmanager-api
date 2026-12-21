package com.clanmanager.api.repository;

import com.clanmanager.api.model.Observacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ObservacaoRepository extends JpaRepository<Observacao, UUID> {

	List<Observacao> findByPessoaIdOrderByCriadaEmDesc(UUID pessoaId);
}
