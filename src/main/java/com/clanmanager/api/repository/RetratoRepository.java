package com.clanmanager.api.repository;

import com.clanmanager.api.domain.JogosDoCla;
import com.clanmanager.api.model.Retrato;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RetratoRepository extends JpaRepository<Retrato, UUID> {

	Optional<Retrato> findFirstByContaTagOrderByColetadoEmDesc(String contaTag);

	List<Retrato> findByContaTagOrderByColetadoEmAsc(String contaTag);

	/** Quando cada total dos Jogos foi visto pela primeira vez, em ordem: bem menos linhas que todos os retratos. */
	@Query("""
			select new com.clanmanager.api.domain.JogosDoCla$Visto(r.contaTag, min(r.coletadoEm), r.jogosTotal)
			from Retrato r group by r.contaTag, r.jogosTotal order by min(r.coletadoEm), r.jogosTotal""")
	List<JogosDoCla.Visto> totaisDosJogos();
}
