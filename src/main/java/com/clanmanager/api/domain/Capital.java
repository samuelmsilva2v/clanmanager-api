package com.clanmanager.api.domain;

import com.clanmanager.api.model.Cla;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Raide;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** "pendentes" é da primeira raide da lista, a atual ou a última. Sem distritos, a Capital não foi liberada. */
public record Capital(String liga, int trofeus, List<Distrito> distritos, List<NaRaide> raides,
		List<Pendente> pendentes) {

	public record Distrito(int id, String nome, int nivel) {
	}

	/**
	 * "medalhas" é o que ganha quem fez os 6 ataques; nula até o jogo fechar a conta. "participantes" é nula nas raides
	 * antigas, que a API não detalha. "parcial" = o app estava desligado no fim.
	 */
	public record NaRaide(Instant inicio, Instant fim, boolean encerrada, boolean parcial, int ouro, int ataques,
			int distritos, int concluidas, Integer medalhas, List<Participante> participantes) {
	}

	public record Participante(String conta, String pessoa, boolean exMembro, int ataques, int limite, int ouro) {
	}

	/** Espera as raides da mais recente para a mais antiga. */
	public static Capital de(Cla cla, List<Raide> raides, List<Conta> contas, List<Pessoa> pessoas, Clock relogio) {
		JsonNode dados = JsonMapper.shared().readTree(cla.getDados());
		List<Distrito> distritos = new ArrayList<>();
		for (JsonNode d : dados.path("clanCapital").path("districts")) {
			distritos.add(new Distrito(d.path("id").asInt(), d.path("name").asString(), d.path("districtHallLevel").asInt()));
		}
		Map<String, Pessoa> donos = Pendente.donos(contas, pessoas);
		Map<String, Conta> porTag = contas.stream().collect(Collectors.toMap(Conta::getTag, Function.identity()));
		Instant agora = Instant.now(relogio);
		return new Capital(dados.path("capitalLeague").path("name").asString(""), dados.path("clanCapitalPoints").asInt(),
				distritos, raides.stream().map(r -> raide(r, porTag, donos, agora)).toList(),
				raides.isEmpty() ? List.of()
						: Pendente.agrupar(pendentes(raides.getFirst(), contas, agora), donos, LocalDate.now(relogio)));
	}

	private static NaRaide raide(Raide raide, Map<String, Conta> porTag, Map<String, Pessoa> donos, Instant agora) {
		JsonNode dados = JsonMapper.shared().readTree(raide.getDados());
		List<Participante> participantes = null;
		if (raide.isComMembros()) {
			participantes = new ArrayList<>();
			for (JsonNode m : dados.path("members")) {
				String tag = m.path("tag").asString();
				Conta conta = porTag.get(tag);
				participantes.add(new Participante(m.path("name").asString(), donos.containsKey(tag) ? donos.get(tag).getNome()
						: null, conta == null || !conta.isNoCla(), m.path("attacks").asInt(), limite(m),
						m.path("capitalResourcesLooted").asInt()));
			}
			participantes.sort(Comparator.comparing(Participante::ouro).reversed());
		}
		boolean finalizada = raide.getEstado().equals("ended");
		boolean passou = !agora.isBefore(raide.getFim());
		int porAtaque = dados.path("offensiveReward").asInt();
		return new NaRaide(raide.getInicio(), raide.getFim(), finalizada || passou, passou && !finalizada,
				dados.path("capitalTotalLoot").asInt(), dados.path("totalAttacks").asInt(),
				dados.path("enemyDistrictsDestroyed").asInt(), dados.path("raidsCompleted").asInt(),
				finalizada && porAtaque > 0 ? porAtaque * 6 + dados.path("defensiveReward").asInt() : null, participantes);
	}

	private static List<Pendente.NaConta> pendentes(Raide raide, List<Conta> contas, Instant agora) {
		// Sem a lista de participantes de uma raide encerrada, não dá para dizer quem faltou.
		boolean aberta = agora.isBefore(raide.getFim());
		if (!raide.isComMembros() && !aberta) {
			return List.of();
		}
		JsonNode membros = JsonMapper.shared().readTree(raide.getDados()).path("members");
		List<Pendente.NaConta> pendentes = new ArrayList<>();
		for (Conta conta : contas) {
			JsonNode membro = Historico.buscar(membros, conta.getTag());
			if (membro == null ? !(aberta ? conta.isNoCla() : Historico.estavaNoCla(conta, raide)) : !conta.isNoCla()) {
				continue;
			}
			int feitos = membro == null ? 0 : membro.path("attacks").asInt();
			int limite = membro == null ? Historico.ATAQUES_DA_RAIDE : limite(membro);
			if (feitos < limite) {
				pendentes.add(new Pendente.NaConta(conta.getTag(), conta.getNome(), conta.getCv(), feitos, limite - feitos));
			}
		}
		return pendentes;
	}

	private static int limite(JsonNode membro) {
		return membro.path("attackLimit").asInt() + membro.path("bonusAttackLimit").asInt();
	}
}
