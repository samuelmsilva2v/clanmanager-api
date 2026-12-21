package com.clanmanager.api.service;

import com.clanmanager.api.clash.ClashApiException;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Mudanca;
import com.clanmanager.api.model.Retrato;
import com.clanmanager.api.model.TipoMudanca;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.MudancaRepository;
import com.clanmanager.api.repository.RetratoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class MembrosService {

	/** Do menor para o maior; "admin" é o ancião na API. */
	static final List<String> CARGOS = List.of("member", "admin", "coLeader", "leader");

	private final ContaRepository contas;
	private final RetratoRepository retratos;
	private final MudancaRepository mudancas;
	private final Clock relogio;

	public MembrosService(ContaRepository contas, RetratoRepository retratos, MudancaRepository mudancas, Clock relogio) {
		this.contas = contas;
		this.retratos = retratos;
		this.mudancas = mudancas;
		this.relogio = relogio;
	}

	public List<String> tagsNoCla(String claTag) {
		return contas.findByClaTag(claTag).stream().filter(Conta::isNoCla).map(Conta::getTag).toList();
	}

	@Transactional
	public void atualizar(String claTag, JsonNode membros) {
		// Um clã nunca fica sem membros: lista vazia é resposta quebrada, não saída em massa.
		if (membros.isEmpty()) {
			throw new ClashApiException("a API não devolveu a lista de membros");
		}
		Instant agora = Instant.now(relogio);
		Map<String, Conta> conhecidas = contas.findByClaTag(claTag).stream()
				.collect(Collectors.toMap(Conta::getTag, Function.identity()));
		boolean primeiraColeta = conhecidas.isEmpty();
		Map<String, Conta> sairam = new HashMap<>(conhecidas);
		for (JsonNode membro : membros) {
			String tag = membro.path("tag").asString();
			String nome = membro.path("name").asString();
			String cargo = membro.path("role").asString();
			Conta conta = conhecidas.get(tag);
			sairam.remove(tag);
			boolean entrou = conta == null || !conta.isNoCla();
			if (conta == null) {
				conta = new Conta();
				conta.setTag(tag);
				conta.setClaTag(claTag);
			}
			else {
				if (!nome.equals(conta.getNome())) {
					registrar(conta, TipoMudanca.NOME, conta.getNome(), nome, agora);
				}
				if (!entrou && !cargo.equals(conta.getCargo())) {
					boolean subiu = CARGOS.indexOf(cargo) > CARGOS.indexOf(conta.getCargo());
					registrar(conta, subiu ? TipoMudanca.PROMOVIDO : TipoMudanca.REBAIXADO, conta.getCargo(), cargo, agora);
				}
			}
			conta.setNome(nome);
			conta.setCargo(cargo);
			conta.setCv(membro.path("townHallLevel").asInt());
			if (entrou) {
				conta.setNoCla(true);
				conta.setEntrouEm(agora);
				conta.setSaiuEm(null);
			}
			contas.save(conta);
			// Na primeira coleta todos já estavam lá: não são entradas.
			if (entrou && !primeiraColeta) {
				registrar(conta, TipoMudanca.ENTROU, null, null, agora);
			}
		}
		for (Conta conta : sairam.values()) {
			if (conta.isNoCla()) {
				conta.setNoCla(false);
				conta.setSaiuEm(agora);
				registrar(conta, TipoMudanca.SAIU, null, null, agora);
			}
		}
	}

	private void registrar(Conta conta, TipoMudanca tipo, String de, String para, Instant agora) {
		Mudanca mudanca = new Mudanca();
		mudanca.setClaTag(conta.getClaTag());
		mudanca.setContaTag(conta.getTag());
		mudanca.setDetectadaEm(agora);
		mudanca.setTipo(tipo);
		mudanca.setDe(de);
		mudanca.setPara(para);
		mudancas.save(mudanca);
	}

	@Transactional
	public void guardarRetrato(String tag, JsonNode perfil) {
		Map<String, Long> conquistas = new HashMap<>();
		long progresso = 0;
		for (JsonNode conquista : perfil.path("achievements")) {
			String nome = conquista.path("name").asString();
			long valor = conquista.path("value").asLong();
			conquistas.put(nome, valor);
			// "Unbreakable" conta defesas vencidas: sobe com a pessoa ausente.
			if (!nome.equals("Unbreakable")) {
				progresso += valor;
			}
		}
		Retrato novo = new Retrato();
		novo.setContaTag(tag);
		novo.setColetadoEm(Instant.now(relogio));
		novo.setDoacoesTemporada(perfil.path("donations").asInt());
		novo.setRecebidasTemporada(perfil.path("donationsReceived").asInt());
		novo.setTrofeus(perfil.path("trophies").asInt());
		novo.setEstrelasGuerra(perfil.path("warStars").asInt());
		novo.setPreferenciaGuerra(perfil.path("warPreference").asString(null));
		novo.setDoacoesTotal(total(conquistas, "Friend in Need"));
		novo.setJogosTotal(total(conquistas, "Games Champion"));
		novo.setCapitalSaqueadoTotal(total(conquistas, "Aggressive Capitalism"));
		novo.setCapitalDoadoTotal(total(conquistas, "Most Valuable Clanmate"));
		novo.setProgresso(progresso);
		if (retratos.findFirstByContaTagOrderByColetadoEmDesc(tag).filter(ultimo -> iguais(ultimo, novo)).isEmpty()) {
			retratos.save(novo);
		}
	}

	// Falhar é melhor que gravar zero: um total zerado viraria pontos falsos na diferença entre retratos.
	private static long total(Map<String, Long> conquistas, String nome) {
		Long valor = conquistas.get(nome);
		if (valor == null) {
			throw new ClashApiException("a conquista \"" + nome + "\" sumiu do perfil");
		}
		return valor;
	}

	private static boolean iguais(Retrato a, Retrato b) {
		return valores(a).equals(valores(b));
	}

	private static List<Object> valores(Retrato r) {
		return List.of(r.getDoacoesTemporada(), r.getRecebidasTemporada(), r.getTrofeus(), r.getEstrelasGuerra(),
				String.valueOf(r.getPreferenciaGuerra()), r.getDoacoesTotal(), r.getJogosTotal(),
				r.getCapitalSaqueadoTotal(), r.getCapitalDoadoTotal(), r.getProgresso());
	}
}
