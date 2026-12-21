package com.clanmanager.api.service;

import com.clanmanager.api.clash.ClashApiException;
import com.clanmanager.api.clash.ClashClient;
import com.clanmanager.api.exception.ColetaEmAndamentoException;
import com.clanmanager.api.model.Cla;
import com.clanmanager.api.model.Coleta;
import com.clanmanager.api.model.GrupoCwl;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.repository.ClaRepository;
import com.clanmanager.api.repository.ColetaRepository;
import com.clanmanager.api.repository.GrupoCwlRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.RaideRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

@Service
public class ColetaService {

	private static final Logger log = LoggerFactory.getLogger(ColetaService.class);

	private static final DateTimeFormatter DATA_DO_JOGO = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss.SSSX");

	private static final String GUERRA_ENCERRADA = "warEnded";

	private final ClashClient clash;
	private final MembrosService membros;
	private final ColetaRepository coletas;
	private final ClaRepository clas;
	private final GuerraRepository guerras;
	private final GrupoCwlRepository gruposCwl;
	private final RaideRepository raides;
	private final Clock relogio;
	private final String claTag;
	private final ReentrantLock trava = new ReentrantLock();

	public ColetaService(ClashClient clash, MembrosService membros, ColetaRepository coletas, ClaRepository clas,
			GuerraRepository guerras, GrupoCwlRepository gruposCwl, RaideRepository raides, Clock relogio,
			@Value("${clanmanager.clash.cla}") String claTag) {
		this.clash = clash;
		this.membros = membros;
		this.coletas = coletas;
		this.clas = clas;
		this.guerras = guerras;
		this.gruposCwl = gruposCwl;
		this.raides = raides;
		this.relogio = relogio;
		this.claTag = claTag;
	}

	/** Cada parte falha sozinha: um erro na guerra não impede guardar a raide. */
	public Coleta coletar() {
		if (!trava.tryLock()) {
			throw new ColetaEmAndamentoException();
		}
		try {
			Coleta coleta = new Coleta();
			coleta.setClaTag(claTag);
			coleta.setInicio(Instant.now(relogio));
			Set<String> erros = new LinkedHashSet<>();
			// Sem o clã (chave, IP ou manutenção), as outras consultas falhariam pelo mesmo motivo.
			if (tentar("Clã", erros, this::coletarCla)) {
				tentar("Guerra", erros, this::coletarGuerra);
				tentar("CWL", erros, this::coletarCwl);
				tentar("Raide", erros, this::coletarRaides);
				for (String tag : membros.tagsNoCla(claTag)) {
					tentar("Perfis", erros, () -> clash.buscar("/players/{tag}", tag)
							.ifPresent(perfil -> membros.guardarRetrato(tag, perfil)));
				}
			}
			coleta.setFim(Instant.now(relogio));
			coleta.setSucesso(erros.isEmpty());
			coleta.setErros(erros.isEmpty() ? null : String.join("\n", erros));
			return coletas.save(coleta);
		}
		finally {
			trava.unlock();
		}
	}

	private static boolean tentar(String parte, Set<String> erros, Runnable acao) {
		try {
			acao.run();
			return true;
		}
		catch (ClashApiException e) {
			log.warn("{}: {}", parte, e.getMessage());
			erros.add(parte + ": " + e.getMessage());
		}
		catch (RuntimeException e) {
			log.error("Falha ao coletar {}", parte, e);
			erros.add(parte + ": erro inesperado (detalhes no log)");
		}
		return false;
	}

	private void coletarCla() {
		JsonNode dados = clash.buscar("/clans/{tag}", claTag)
				.orElseThrow(() -> new ClashApiException("Clã " + claTag + " não encontrado; confira a tag no .env"));
		Cla cla = new Cla();
		cla.setTag(claTag);
		cla.setAtualizadoEm(Instant.now(relogio));
		cla.setDados(dados.toString());
		clas.save(cla);
		membros.atualizar(claTag, dados.path("memberList"));
	}

	private void coletarGuerra() {
		clash.buscar("/clans/{tag}/currentwar", claTag)
				// Sem preparação = fora de guerra; sem ataques por membro = guerra da CWL, guardada em coletarCwl.
				.filter(g -> g.has("preparationStartTime") && g.has("attacksPerMember"))
				.ifPresent(g -> guardarGuerra(claTag + "@" + g.path("preparationStartTime").asString(), null, g));
	}

	private void coletarCwl() {
		clash.buscar("/clans/{tag}/currentwar/leaguegroup", claTag).filter(g -> g.has("season")).ifPresent(dados -> {
			String temporada = dados.path("season").asString();
			GrupoCwl grupo = new GrupoCwl();
			grupo.setId(claTag + "@" + temporada);
			grupo.setClaTag(claTag);
			grupo.setTemporada(temporada);
			grupo.setAtualizadoEm(Instant.now(relogio));
			grupo.setDados(dados.toString());
			gruposCwl.save(grupo);
			for (JsonNode rodada : dados.path("rounds")) {
				for (JsonNode tag : rodada.path("warTags")) {
					String id = tag.asString();
					// "#0" = rodada ainda não sorteada. Guerra encerrada não muda mais.
					if (!id.equals("#0")
							&& guerras.findById(id).filter(g -> g.getEstado().equals(GUERRA_ENCERRADA)).isEmpty()) {
						clash.buscar("/clanwarleagues/wars/{tag}", id).ifPresent(g -> guardarGuerra(id, temporada, g));
					}
				}
			}
		});
	}

	private void guardarGuerra(String id, String temporada, JsonNode dados) {
		Guerra guerra = new Guerra();
		guerra.setId(id);
		guerra.setClaTag(claTag);
		guerra.setTemporada(temporada);
		guerra.setNossa(claTag.equals(dados.path("clan").path("tag").asString())
				|| claTag.equals(dados.path("opponent").path("tag").asString()));
		guerra.setEstado(dados.path("state").asString());
		guerra.setInicio(data(dados, "startTime"));
		guerra.setFim(data(dados, "endTime"));
		guerra.setAtualizadoEm(Instant.now(relogio));
		guerra.setDados(dados.toString());
		guerras.save(guerra);
	}

	private void coletarRaides() {
		JsonNode temporadas = clash.buscar("/clans/{tag}/capitalraidseasons?limit=10", claTag)
				.orElseThrow(() -> new ClashApiException("raides não encontradas")).path("items");
		for (JsonNode dados : temporadas) {
			String id = claTag + "@" + dados.path("startTime").asString();
			boolean comMembros = !dados.path("members").isEmpty();
			// A API para de listar os participantes quando a raide deixa de ser a mais recente: não perder os que já temos.
			if (!comMembros && raides.findById(id).filter(Raide::isComMembros).isPresent()) {
				continue;
			}
			Raide raide = new Raide();
			raide.setId(id);
			raide.setClaTag(claTag);
			raide.setEstado(dados.path("state").asString());
			raide.setInicio(data(dados, "startTime"));
			raide.setFim(data(dados, "endTime"));
			raide.setComMembros(comMembros);
			raide.setAtualizadoEm(Instant.now(relogio));
			raide.setDados(dados.toString());
			raides.save(raide);
		}
	}

	private static Instant data(JsonNode dados, String campo) {
		return OffsetDateTime.parse(dados.path(campo).asString(), DATA_DO_JOGO).toInstant();
	}
}
