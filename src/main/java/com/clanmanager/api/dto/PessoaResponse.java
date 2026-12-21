package com.clanmanager.api.dto;

import com.clanmanager.api.domain.Situacao;
import com.clanmanager.api.model.AceitaDeVolta;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** "cargo" é o mais alto entre as contas no clã; "saiuEm" só vem para ex-membro. */
public record PessoaResponse(UUID id, String nome, String whatsapp, Situacao situacao, LocalDate ausenteAte, String cargo,
		Instant noClaDesde, Instant saiuEm, String saidaMotivo, AceitaDeVolta aceitaDeVolta, String contaPrincipal,
		List<ContaResponse> contas, List<String> alertas) {
}
