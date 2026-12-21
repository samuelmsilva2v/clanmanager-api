package com.clanmanager.api.service;

import com.clanmanager.api.domain.AvaliacaoDoMes;
import com.clanmanager.api.domain.JogosDoCla;
import com.clanmanager.api.domain.Requisitos;
import com.clanmanager.api.dto.AjusteRequest;
import com.clanmanager.api.dto.SorteioResponse;
import com.clanmanager.api.dto.SorteioResponse.Ajuste;
import com.clanmanager.api.dto.SorteioResponse.Candidato;
import com.clanmanager.api.dto.SorteioResponse.Realizado;
import com.clanmanager.api.exception.RegraDeNegocioException;
import com.clanmanager.api.model.Coleta;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Regras;
import com.clanmanager.api.model.Sorteio;
import com.clanmanager.api.model.SorteioAjuste;
import com.clanmanager.api.model.SorteioParticipante;
import com.clanmanager.api.repository.ColetaRepository;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.PessoaRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.repository.RegrasRepository;
import com.clanmanager.api.repository.RetratoRepository;
import com.clanmanager.api.repository.SorteioAjusteRepository;
import com.clanmanager.api.repository.SorteioParticipanteRepository;
import com.clanmanager.api.repository.SorteioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.text.Collator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class SorteioService {

	private final SorteioRepository sorteios;
	private final SorteioParticipanteRepository participantes;
	private final SorteioAjusteRepository ajustes;
	private final PessoaRepository pessoas;
	private final ContaRepository contas;
	private final GuerraRepository guerras;
	private final RaideRepository raides;
	private final RetratoRepository retratos;
	private final ColetaRepository coletas;
	private final RegrasRepository regras;
	private final Clock relogio;
	private final String claTag;
	private final SecureRandom acaso = new SecureRandom();

	public SorteioService(SorteioRepository sorteios, SorteioParticipanteRepository participantes,
			SorteioAjusteRepository ajustes, PessoaRepository pessoas, ContaRepository contas, GuerraRepository guerras,
			RaideRepository raides, RetratoRepository retratos, ColetaRepository coletas, RegrasRepository regras,
			Clock relogio, @Value("${clanmanager.clash.cla}") String claTag) {
		this.sorteios = sorteios;
		this.participantes = participantes;
		this.ajustes = ajustes;
		this.pessoas = pessoas;
		this.contas = contas;
		this.guerras = guerras;
		this.raides = raides;
		this.retratos = retratos;
		this.coletas = coletas;
		this.regras = regras;
		this.relogio = relogio;
		this.claTag = claTag;
	}

	@Transactional(readOnly = true)
	public SorteioResponse ver(YearMonth mes) {
		List<Sorteio> feitos = sorteios.findByClaTagOrderByMesDescOrdemDesc(claTag);
		Map<UUID, List<SorteioParticipante>> nomes = participantes.findAllByOrderByNomeAsc().stream()
				.collect(Collectors.groupingBy(SorteioParticipante::getSorteioId));
		List<Realizado> realizados = feitos.stream().map(s -> {
			List<SorteioParticipante> lista = nomes.getOrDefault(s.getId(), List.of());
			return new Realizado(s.getMes(), s.getRealizadoEm(), s.getMotivo(),
					lista.stream().filter(SorteioParticipante::isVencedor).map(SorteioParticipante::getNome).findFirst()
							.orElse(null),
					lista.stream().map(SorteioParticipante::getNome).toList());
		}).toList();
		return new SorteioResponse(mes.toString(), mes.atEndOfMonth(), liberado(mes),
				contas.findByClaTag(claTag).stream().filter(c -> c.isNoCla() && c.getPessoaId() == null).count(),
				candidatos(mes, feitos, nomes), realizados);
	}

	public void ajustar(YearMonth mes, UUID pessoaId, AjusteRequest request) {
		if (!pessoas.existsById(pessoaId)) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Pessoa não encontrada");
		}
		SorteioAjuste ajuste = ajustes.findByMesAndPessoaId(mes.toString(), pessoaId).orElseGet(SorteioAjuste::new);
		ajuste.setMes(mes.toString());
		ajuste.setPessoaId(pessoaId);
		ajuste.setIncluir(request.incluir());
		ajuste.setMotivo(request.motivo().strip());
		ajustes.save(ajuste);
	}

	public void desfazerAjuste(YearMonth mes, UUID pessoaId) {
		ajustes.findByMesAndPessoaId(mes.toString(), pessoaId).ifPresent(ajustes::delete);
	}

	public void sortear(YearMonth mes, String motivo) {
		if (!liberado(mes)) {
			throw new RegraDeNegocioException("O sorteio só pode ser feito a partir do último dia do mês");
		}
		SorteioResponse atual = ver(mes);
		int anteriores = (int) atual.realizados().stream().filter(r -> r.mes().equals(mes.toString())).count();
		if (anteriores > 0 && (motivo == null || motivo.isBlank())) {
			throw new RegraDeNegocioException("O sorteio deste mês já foi feito; informe o motivo para refazer");
		}
		List<Candidato> aptos = atual.candidatos().stream().filter(Candidato::participa).toList();
		if (aptos.isEmpty()) {
			throw new RegraDeNegocioException("Ninguém está apto para o sorteio");
		}
		Sorteio sorteio = new Sorteio();
		sorteio.setClaTag(claTag);
		sorteio.setMes(mes.toString());
		// Dois cliques ao mesmo tempo: a chave única (mês, ordem) barra o segundo.
		sorteio.setOrdem(anteriores + 1);
		sorteio.setRealizadoEm(Instant.now(relogio));
		sorteio.setMotivo(anteriores > 0 ? motivo.strip() : null);
		UUID id = sorteios.saveAndFlush(sorteio).getId();
		Candidato vencedor = aptos.get(acaso.nextInt(aptos.size()));
		for (Candidato apto : aptos) {
			SorteioParticipante participante = new SorteioParticipante();
			participante.setSorteioId(id);
			participante.setPessoaId(apto.pessoaId());
			participante.setNome(apto.nome());
			participante.setMotivoInclusao(apto.ajuste() == null ? null : apto.ajuste().motivo());
			participante.setVencedor(apto == vencedor);
			participantes.save(participante);
		}
	}

	private boolean liberado(YearMonth mes) {
		return !LocalDate.now(relogio).isBefore(mes.atEndOfMonth());
	}

	private List<Candidato> candidatos(YearMonth mes, List<Sorteio> feitos, Map<UUID, List<SorteioParticipante>> nomes) {
		Coleta primeira = coletas.findFirstBySucessoTrueOrderByInicioAsc().orElse(null);
		if (primeira == null) {
			return List.of();
		}
		Instant inicio = mes.atDay(1).atStartOfDay(relogio.getZone()).toInstant();
		Instant fimDoMes = mes.plusMonths(1).atDay(1).atStartOfDay(relogio.getZone()).toInstant();
		Instant agora = Instant.now(relogio);
		Instant corte = agora.isBefore(fimDoMes) ? agora : fimDoMes;
		Regras vigentes = regras.findById(Regras.ID).orElseThrow();
		List<Conta> todas = contas.findByClaTag(claTag);
		List<Pessoa> cadastradas = pessoas.findAll();
		AvaliacaoDoMes avaliacao = new AvaliacaoDoMes(mes, inicio, corte, vigentes,
				guerras.findByNossaTrueAndFimGreaterThanEqualAndFimLessThan(inicio, corte),
				raides.findByFimGreaterThanEqualAndFimLessThan(inicio, corte),
				JogosDoCla.de(retratos.totaisDosJogos(), todas, cadastradas, vigentes.getJogosMinimo(), relogio),
				retratos.totaisDeDoacoes(), primeira.getFim());

		UUID ultimoGanhador = feitos.stream().filter(s -> s.getMes().equals(mes.minusMonths(1).toString())).findFirst()
				.flatMap(s -> nomes.getOrDefault(s.getId(), List.of()).stream().filter(SorteioParticipante::isVencedor)
						.findFirst())
				.map(SorteioParticipante::getPessoaId).orElse(null);
		Map<UUID, SorteioAjuste> porPessoa = ajustes.findByMes(mes.toString()).stream()
				.collect(Collectors.toMap(SorteioAjuste::getPessoaId, Function.identity()));
		Map<UUID, List<Conta>> contasDa = todas.stream().filter(c -> c.isNoCla() && c.getPessoaId() != null)
				.collect(Collectors.groupingBy(Conta::getPessoaId));

		List<Candidato> candidatos = new ArrayList<>();
		for (Pessoa pessoa : cadastradas) {
			List<Conta> noCla = contasDa.get(pessoa.getId());
			if (noCla == null) {
				continue;
			}
			String impedimento = noCla.stream().anyMatch(c -> c.getCargo().equals("leader")) ? "Líder do clã não participa"
					: pessoa.getId().equals(ultimoGanhador) ? "Ganhou no mês passado" : null;
			SorteioAjuste ajuste = porPessoa.get(pessoa.getId());
			Requisitos requisitos = avaliacao.avaliar(pessoa, noCla);
			boolean participa = impedimento == null
					&& (ajuste == null ? requisitos.grupo() == Requisitos.Grupo.APTO : ajuste.isIncluir());
			candidatos.add(new Candidato(pessoa.getId(), pessoa.getNome(), participa, requisitos.grupo(), impedimento,
					ajuste == null ? null : new Ajuste(ajuste.isIncluir(), ajuste.getMotivo()), requisitos));
		}
		candidatos.sort(Comparator.comparing(Candidato::nome, Collator.getInstance(Locale.of("pt", "BR"))));
		return candidatos;
	}
}
