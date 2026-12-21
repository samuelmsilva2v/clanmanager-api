package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A guerra em andamento ou, sem nenhuma, a última. "parcial" = o app estava desligado no fim, e pode faltar ataque.
 */
public record GuerraAtual(Estado estado, boolean parcial, Instant inicio, Instant fim, int tamanho, int ataquesPorConta,
		Lado nos, Lado eles, List<Pendente> pendentes, List<Ataque> ataques) {

	public enum Estado {
		PREPARACAO, EM_ANDAMENTO, ENCERRADA
	}

	public record Lado(String nome, int estrelas, double destruicao, int ataques) {
	}

	/** Pessoa com ataques sobrando. Conta sem dono vem sozinha, com o nome do jogo e sem "pessoaId". */
	public record Pendente(UUID pessoaId, String nome, String whatsapp, LocalDate ausenteAte, int restantes,
			List<ContaPendente> contas) {
	}

	public record ContaPendente(String tag, String nome, int cv, int restantes) {
	}

	public record Ataque(int ordem, String conta, String pessoa, int alvoPosicao, String alvo, int alvoCv, int estrelas,
			int destruicao) {
	}

	public static GuerraAtual de(Guerra guerra, List<Conta> contas, List<Pessoa> pessoas, Clock relogio) {
		DadosDaGuerra lados = DadosDaGuerra.de(guerra);
		int ataquesPorConta = lados.dados().path("attacksPerMember").asInt();
		Instant agora = Instant.now(relogio);
		boolean finalizada = guerra.getEstado().equals("warEnded");
		boolean passou = !agora.isBefore(guerra.getFim());
		Estado estado = finalizada || passou ? Estado.ENCERRADA
				: agora.isBefore(guerra.getInicio()) ? Estado.PREPARACAO : Estado.EM_ANDAMENTO;

		Map<UUID, Pessoa> porId = new HashMap<>();
		pessoas.forEach(p -> porId.put(p.getId(), p));
		Map<String, Pessoa> donos = new HashMap<>();
		contas.stream().filter(c -> c.getPessoaId() != null).forEach(c -> donos.put(c.getTag(), porId.get(c.getPessoaId())));
		Map<String, JsonNode> alvos = new HashMap<>();
		lados.eles().path("members").forEach(m -> alvos.put(m.path("tag").asString(), m));

		Map<Object, List<ContaPendente>> pendentes = new LinkedHashMap<>();
		List<Ataque> ataques = new ArrayList<>();
		for (JsonNode membro : lados.nos().path("members")) {
			String tag = membro.path("tag").asString();
			String nome = membro.path("name").asString();
			Pessoa dono = donos.get(tag);
			for (JsonNode a : membro.path("attacks")) {
				JsonNode alvo = alvos.get(a.path("defenderTag").asString());
				ataques.add(new Ataque(a.path("order").asInt(), nome, dono == null ? null : dono.getNome(),
						alvo.path("mapPosition").asInt(), alvo.path("name").asString(), alvo.path("townhallLevel").asInt(),
						a.path("stars").asInt(), a.path("destructionPercentage").asInt()));
			}
			int restantes = ataquesPorConta - membro.path("attacks").size();
			if (restantes > 0) {
				pendentes.computeIfAbsent(dono == null ? tag : dono, k -> new ArrayList<>())
						.add(new ContaPendente(tag, nome, membro.path("townhallLevel").asInt(), restantes));
			}
		}
		ataques.sort(Comparator.comparing(Ataque::ordem).reversed());
		LocalDate hoje = LocalDate.now(relogio);
		return new GuerraAtual(estado, passou && !finalizada, guerra.getInicio(), guerra.getFim(),
				lados.dados().path("teamSize").asInt(), ataquesPorConta, lado(lados.nos()), lado(lados.eles()),
				pendentes.entrySet().stream().map(e -> pendente(e.getKey(), e.getValue(), hoje))
						.sorted(Comparator.comparing(Pendente::restantes).reversed().thenComparing(Pendente::nome)).toList(),
				ataques);
	}

	private static Pendente pendente(Object dono, List<ContaPendente> contas, LocalDate hoje) {
		int restantes = contas.stream().mapToInt(ContaPendente::restantes).sum();
		return dono instanceof Pessoa p
				? new Pendente(p.getId(), p.getNome(), p.getWhatsapp(), p.ausenteAte(hoje), restantes, contas)
				: new Pendente(null, contas.getFirst().nome(), null, null, restantes, contas);
	}

	private static Lado lado(JsonNode cla) {
		return new Lado(cla.path("name").asString(), cla.path("stars").asInt(),
				cla.path("destructionPercentage").asDouble(), cla.path("attacks").asInt());
	}
}
