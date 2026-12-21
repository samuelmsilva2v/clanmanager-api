package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Pessoa com ataques sobrando. Conta sem dono vem sozinha, com o nome do jogo e sem "pessoaId". */
public record Pendente(UUID pessoaId, String nome, String whatsapp, LocalDate ausenteAte, int feitos, int restantes,
		List<NaConta> contas) {

	public record NaConta(String tag, String nome, int cv, int feitos, int restantes) {
	}

	/** Quem tem mais ataques sobrando vem primeiro. */
	static List<Pendente> agrupar(List<NaConta> contas, Map<String, Pessoa> donos, LocalDate hoje) {
		Map<Object, List<NaConta>> porDono = new LinkedHashMap<>();
		for (NaConta conta : contas) {
			Pessoa dono = donos.get(conta.tag());
			porDono.computeIfAbsent(dono == null ? conta.tag() : dono, k -> new ArrayList<>()).add(conta);
		}
		return porDono.entrySet().stream().map(e -> de(e.getKey(), e.getValue(), hoje))
				.sorted(Comparator.comparing(Pendente::restantes).reversed().thenComparing(Pendente::nome)).toList();
	}

	private static Pendente de(Object dono, List<NaConta> contas, LocalDate hoje) {
		int feitos = contas.stream().mapToInt(NaConta::feitos).sum();
		int restantes = contas.stream().mapToInt(NaConta::restantes).sum();
		return dono instanceof Pessoa p
				? new Pendente(p.getId(), p.getNome(), p.getWhatsapp(), p.ausenteAte(hoje), feitos, restantes, contas)
				: new Pendente(null, contas.getFirst().nome(), null, null, feitos, restantes, contas);
	}

	/** Tag da conta → pessoa; contas sem dono ficam de fora. */
	static Map<String, Pessoa> donos(List<Conta> contas, List<Pessoa> pessoas) {
		Map<UUID, Pessoa> porId = pessoas.stream().collect(Collectors.toMap(Pessoa::getId, Function.identity()));
		Map<String, Pessoa> donos = new HashMap<>();
		contas.stream().filter(c -> c.getPessoaId() != null).forEach(c -> donos.put(c.getTag(), porId.get(c.getPessoaId())));
		return donos;
	}
}
