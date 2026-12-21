package com.clanmanager.api.domain;

import java.time.Instant;

/** Um total acumulado da conta e quando a coleta o viu pela primeira vez. */
public record Visto(String contaTag, Instant em, long total) {
}
