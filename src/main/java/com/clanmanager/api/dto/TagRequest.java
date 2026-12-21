package com.clanmanager.api.dto;

import jakarta.validation.constraints.NotBlank;

public record TagRequest(@NotBlank String tag) {
}
