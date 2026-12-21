package com.clanmanager.api.dto;

import com.clanmanager.api.model.Conta;

/** Cargo nulo fora do clã. */
public record ContaResponse(String tag, String nome, int cv, String cargo, boolean noCla) {

	public static ContaResponse de(Conta conta) {
		return new ContaResponse(conta.getTag(), conta.getNome(), conta.getCv(), conta.isNoCla() ? conta.getCargo() : null,
				conta.isNoCla());
	}
}
