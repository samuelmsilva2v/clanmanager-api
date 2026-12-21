package com.clanmanager.api.dto;

import java.util.List;

public record MembrosResponse(List<PessoaResponse> pessoas, List<ContaResponse> semDono) {
}
