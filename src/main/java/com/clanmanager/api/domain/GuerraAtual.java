package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.MissingNode;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

	public record Ataque(int ordem, String conta, String pessoa, int alvoPosicao, String alvo, int alvoCv, int estrelas,
			int destruicao) {
	}

	public static GuerraAtual de(Guerra guerra, List<Conta> contas, List<Pessoa> pessoas, Clock relogio) {
		DadosDaGuerra lados = DadosDaGuerra.de(guerra);
		int ataquesPorConta = lados.ataquesPorConta();
		Instant agora = Instant.now(relogio);
		boolean finalizada = guerra.getEstado().equals("warEnded");
		boolean passou = !agora.isBefore(guerra.getFim());
		Estado estado = finalizada || passou ? Estado.ENCERRADA
				: agora.isBefore(guerra.getInicio()) ? Estado.PREPARACAO : Estado.EM_ANDAMENTO;

		Map<String, Pessoa> donos = Pendente.donos(contas, pessoas);
		Map<String, JsonNode> alvos = new HashMap<>();
		lados.eles().path("members").forEach(m -> alvos.put(m.path("tag").asString(), m));

		List<Pendente.NaConta> pendentes = new ArrayList<>();
		List<Ataque> ataques = new ArrayList<>();
		for (JsonNode membro : lados.nos().path("members")) {
			String tag = membro.path("tag").asString();
			String nome = membro.path("name").asString();
			Pessoa dono = donos.get(tag);
			for (JsonNode a : membro.path("attacks")) {
				JsonNode alvo = alvos.getOrDefault(a.path("defenderTag").asString(), MissingNode.getInstance());
				ataques.add(new Ataque(a.path("order").asInt(), nome, dono == null ? null : dono.getNome(),
						alvo.path("mapPosition").asInt(), alvo.path("name").asString(), alvo.path("townhallLevel").asInt(),
						a.path("stars").asInt(), a.path("destructionPercentage").asInt()));
			}
			int feitos = membro.path("attacks").size();
			if (feitos < ataquesPorConta) {
				pendentes.add(new Pendente.NaConta(tag, nome, membro.path("townhallLevel").asInt(), feitos,
						ataquesPorConta - feitos));
			}
		}
		ataques.sort(Comparator.comparing(Ataque::ordem).reversed());
		return new GuerraAtual(estado, passou && !finalizada, guerra.getInicio(), guerra.getFim(),
				lados.dados().path("teamSize").asInt(), ataquesPorConta, lado(lados.nos()), lado(lados.eles()),
				Pendente.agrupar(pendentes, donos, LocalDate.now(relogio)), ataques);
	}

	private static Lado lado(JsonNode cla) {
		return new Lado(cla.path("name").asString(), cla.path("stars").asInt(),
				cla.path("destructionPercentage").asDouble(), cla.path("attacks").asInt());
	}
}
