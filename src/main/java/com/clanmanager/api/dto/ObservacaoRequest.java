package com.clanmanager.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ObservacaoRequest(@NotBlank @Size(max = 1000) String texto) {
}
