package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.model.Regras;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** O que pede a atenção do líder em cada pessoa, só com eventos já encerrados. */
public class Alertas {

	private final JsonNode nossosNaGuerra;
	private final Raide raide;
	private final JsonNode membrosNaRaide;
	private final JogosDoCla.Edicao jogos;
	private final Map<String, Instant> ultimaAtividade = new HashMap<>();
	private final Instant ultimaColeta;
	private final Regras regras;

	/** Guerra e raide são as últimas encerradas; nulas quando não há. Espera "progressos" em ordem de tempo. */
	public Alertas(Guerra guerra, Raide raide, JogosDoCla jogos, List<Visto> progressos, Instant ultimaColeta,
			Regras regras) {
		this.nossosNaGuerra = guerra == null ? null : DadosDaGuerra.de(guerra).nos().path("members");
		this.raide = raide;
		this.membrosNaRaide = raide == null ? null : JsonMapper.shared().readTree(raide.getDados()).path("members");
		this.jogos = jogos.edicoes().stream().filter(e -> !e.fim().isAfter(ultimaColeta)).findFirst().orElse(null);
		progressos.forEach(p -> ultimaAtividade.put(p.contaTag(), p.em()));
		this.ultimaColeta = ultimaColeta;
		this.regras = regras;
	}

	/** Vazio para quem avisou ausência ou saiu do clã. */
	public List<String> de(Pessoa pessoa, List<Conta> contas, LocalDate hoje) {
		List<Conta> noCla = contas.stream().filter(Conta::isNoCla).toList();
		if (noCla.isEmpty() || pessoa.ausenteAte(hoje) != null) {
			return List.of();
		}
		List<String> alertas = new ArrayList<>();
		if (nossosNaGuerra != null && noCla.stream().map(c -> Historico.buscar(nossosNaGuerra, c.getTag()))
				.anyMatch(m -> m != null && m.path("attacks").isEmpty())) {
			alertas.add("Não atacou na última guerra");
		}
		Conta principal = contaAvaliada(pessoa, noCla);
		if (raide != null && Historico.buscar(membrosNaRaide, principal.getTag()) == null
				&& Historico.estavaNoCla(principal, raide)) {
			alertas.add("Não atacou na última raide");
		}
		if (jogos != null && jogos.contas().stream().anyMatch(c -> c.tag().equals(principal.getTag()) && !c.parcial()
				&& c.pontos() < regras.getJogosMinimo())) {
			alertas.add("Abaixo do mínimo nos Jogos");
		}
		// Até a última coleta, e não até agora: com o app desligado não dá para saber se a pessoa jogou.
		noCla.stream().map(c -> ultimaAtividade.get(c.getTag())).filter(Objects::nonNull).max(Instant::compareTo)
				.map(em -> Duration.between(em, ultimaColeta).toDays()).filter(dias -> dias > regras.getDiasSemAtividade())
				.ifPresent(dias -> alertas.add(dias + " dias sem atividade"));
		return alertas;
	}

	/** A principal; se ela estiver fora do clã, a mais forte das que estão. */
	static Conta contaAvaliada(Pessoa pessoa, List<Conta> noCla) {
		return noCla.stream().filter(c -> c.getTag().equals(pessoa.getContaPrincipal())).findFirst()
				.orElseGet(() -> noCla.stream().max(Comparator.comparing(Conta::getCv)).orElseThrow());
	}
}
