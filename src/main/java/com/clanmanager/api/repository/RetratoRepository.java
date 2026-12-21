package com.clanmanager.api.repository;

import com.clanmanager.api.domain.Visto;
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
			select new com.clanmanager.api.domain.Visto(r.contaTag, min(r.coletadoEm), r.jogosTotal)
			from Retrato r group by r.contaTag, r.jogosTotal order by min(r.coletadoEm), r.jogosTotal""")
	List<Visto> totaisDosJogos();

	@Query("""
			select new com.clanmanager.api.domain.Visto(r.contaTag, min(r.coletadoEm), r.doacoesTotal)
			from Retrato r group by r.contaTag, r.doacoesTotal order by min(r.coletadoEm), r.doacoesTotal""")
	List<Visto> totaisDeDoacoes();

	/** Cada valor do progresso e quando foi visto primeiro: o último de cada conta é a última atividade. */
	@Query("""
			select new com.clanmanager.api.domain.Visto(r.contaTag, min(r.coletadoEm), r.progresso)
			from Retrato r group by r.contaTag, r.progresso order by min(r.coletadoEm), r.progresso""")
	List<Visto> progressos();
}
