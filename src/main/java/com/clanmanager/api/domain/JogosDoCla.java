package com.clanmanager.api.domain;

import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Pontos por edição, da mais recente para a mais antiga. A API só dá o total da vida da conta: os pontos são a
 * diferença entre o que a coleta viu. "proximoInicio" é a próxima edição.
 */
public record JogosDoCla(int minimo, Instant proximoInicio, List<Edicao> edicoes) {

	static final int MINIMO = 4000;

	// Do dia 22 ao 28, às 8h UTC.
	private static final Duration ATE_O_INICIO = Duration.ofDays(21).plusHours(8);
	private static final Duration DURACAO = Duration.ofDays(6);

	public record Visto(String contaTag, Instant em, long total) {
	}

	/** "exigidas" e "cumpriram" não contam contas secundárias, para as quais o mínimo é só informativo. */
	public record Edicao(YearMonth mes, Instant inicio, Instant fim, long total, long exigidas, long cumpriram,
			List<NaConta> contas) {
	}

	/** "parcial" = a primeira coleta da conta foi com os Jogos em andamento; pontos anteriores a ela não aparecem. */
	public record NaConta(String tag, String nome, int cv, UUID pessoaId, String pessoa, boolean secundaria,
			boolean exMembro, long pontos, boolean parcial) {
	}

	/** Um ponto visto depois do fim ainda é da edição que acabou: a seguinte não começou. */
	static YearMonth edicaoEm(Instant instante) {
		return YearMonth.from(instante.minus(ATE_O_INICIO).atZone(ZoneOffset.UTC));
	}

	private static Instant inicio(YearMonth mes) {
		return mes.atDay(1).atStartOfDay(ZoneOffset.UTC).toInstant().plus(ATE_O_INICIO);
	}

	/** Espera "vistos" em ordem de tempo. */
	public static JogosDoCla de(List<Visto> vistos, List<Conta> contas, List<Pessoa> pessoas, Clock relogio) {
		Instant agora = Instant.now(relogio);
		YearMonth atual = edicaoEm(agora);
		Map<String, Pessoa> donos = Pendente.donos(contas, pessoas);
		Map<String, List<Visto>> porConta = vistos.stream().collect(Collectors.groupingBy(Visto::contaTag));
		List<Edicao> edicoes = new ArrayList<>();
		// Edições encerradas antes da primeira coleta não têm o que mostrar.
		for (YearMonth mes = atual; !vistos.isEmpty() && inicio(mes).plus(DURACAO).isAfter(vistos.getFirst().em());
				mes = mes.minusMonths(1)) {
			edicoes.add(edicao(mes, porConta, contas, donos));
		}
		return new JogosDoCla(MINIMO, inicio(atual.plusMonths(1)), edicoes);
	}

	private static Edicao edicao(YearMonth mes, Map<String, List<Visto>> porConta, List<Conta> contas,
			Map<String, Pessoa> donos) {
		Instant inicio = inicio(mes);
		Instant fim = inicio.plus(DURACAO);
		List<NaConta> linhas = new ArrayList<>();
		for (Conta conta : contas) {
			List<Visto> vistos = porConta.getOrDefault(conta.getTag(), List.of());
			long pontos = pontos(mes, vistos);
			boolean participava = conta.getEntrouEm() != null && conta.getEntrouEm().isBefore(fim)
					&& (conta.isNoCla() || conta.getSaiuEm().isAfter(inicio));
			if (vistos.isEmpty() || (pontos == 0 && !participava)) {
				continue;
			}
			Pessoa dono = donos.get(conta.getTag());
			linhas.add(new NaConta(conta.getTag(), conta.getNome(), conta.getCv(), dono == null ? null : dono.getId(),
					dono == null ? null : dono.getNome(), dono != null && !conta.getTag().equals(dono.getContaPrincipal()),
					!conta.isNoCla(), pontos, vistos.getFirst().em().isAfter(inicio)));
		}
		linhas.sort(Comparator.comparing(NaConta::pontos).thenComparing(NaConta::nome));
		List<NaConta> exigidas = linhas.stream().filter(l -> !l.secundaria()).toList();
		return new Edicao(mes, inicio, fim, linhas.stream().mapToLong(NaConta::pontos).sum(), exigidas.size(),
				exigidas.stream().filter(l -> l.pontos() >= MINIMO).count(), linhas);
	}

	private static long pontos(YearMonth mes, List<Visto> vistos) {
		long soma = 0;
		for (int i = 1; i < vistos.size(); i++) {
			if (edicaoEm(vistos.get(i).em()).equals(mes)) {
				soma += vistos.get(i).total() - vistos.get(i - 1).total();
			}
		}
		return soma;
	}
}
