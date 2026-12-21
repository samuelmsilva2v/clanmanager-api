package com.clanmanager.api.repository;

import com.clanmanager.api.model.SorteioAjuste;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SorteioAjusteRepository extends JpaRepository<SorteioAjuste, UUID> {

	List<SorteioAjuste> findByMes(String mes);

	Optional<SorteioAjuste> findByMesAndPessoaId(String mes, UUID pessoaId);
}
