package com.clanmanager.api.repository;

import com.clanmanager.api.model.SorteioParticipante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SorteioParticipanteRepository extends JpaRepository<SorteioParticipante, UUID> {

	List<SorteioParticipante> findAllByOrderByNomeAsc();

	@Modifying
	@Query("update SorteioParticipante p set p.nome = 'Dados apagados', p.motivoInclusao = null where p.pessoaId = :pessoaId")
	void apagarDadosPessoais(UUID pessoaId);
}
