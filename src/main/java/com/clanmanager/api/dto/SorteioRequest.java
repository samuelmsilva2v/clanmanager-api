package com.clanmanager.api.dto;

import jakarta.validation.constraints.Size;

/** O motivo só é exigido para refazer. */
public record SorteioRequest(@Size(max = 300) String motivo) {
}
