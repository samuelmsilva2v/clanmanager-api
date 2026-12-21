package com.clanmanager.api.dto;

import com.clanmanager.api.model.AceitaDeVolta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PessoaRequest(@NotBlank @Size(max = 100) String nome, @Size(max = 30) String whatsapp,
		LocalDate ausenteAte, @Size(max = 300) String saidaMotivo, AceitaDeVolta aceitaDeVolta) {
}
