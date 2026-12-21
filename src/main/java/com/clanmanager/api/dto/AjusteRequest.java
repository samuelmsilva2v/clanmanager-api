package com.clanmanager.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AjusteRequest(boolean incluir, @NotBlank @Size(max = 300) String motivo) {
}
