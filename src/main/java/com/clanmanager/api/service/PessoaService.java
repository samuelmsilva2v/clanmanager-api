package com.clanmanager.api.service;

import com.clanmanager.api.clash.ClashApiException;
import com.clanmanager.api.clash.ClashClient;
import com.clanmanager.api.domain.Alertas;
import com.clanmanager.api.domain.Historico;
import com.clanmanager.api.domain.Situacao;
import com.clanmanager.api.dto.ContaResponse;
import com.clanmanager.api.dto.FichaResponse;
import com.clanmanager.api.dto.MembrosResponse;
import com.clanmanager.api.dto.ObservacaoResponse;
import com.clanmanager.api.dto.PessoaRequest;
import com.clanmanager.api.dto.PessoaResponse;
import com.clanmanager.api.exception.RegraDeNegocioException;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Observacao;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.ObservacaoRepository;
import com.clanmanager.api.repository.PessoaRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.repository.RetratoRepository;
import com.clanmanager.api.repository.SorteioParticipanteRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

import java.text.Collator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class PessoaService {

	private final PessoaRepository pessoas;
	private final ContaRepository contas;
	private final ObservacaoRepository observacoes;
	private final GuerraRepository guerras;
	private final RaideRepository raides;
	private final RetratoRepository retratos;
	private final SorteioParticipanteRepository sorteados;
	private final AlertasService alertas;
	private final ClashClient clash;
	private final Clock relogio;
	private final String claTag;

	public PessoaService(PessoaRepository pessoas, ContaRepository contas, ObservacaoRepository observacoes,
			GuerraRepository guerras, RaideRepository raides, RetratoRepository retratos,
			SorteioParticipanteRepository sorteados, AlertasService alertas, ClashClient clash, Clock relogio,
			@Value("${clanmanager.clash.cla}") String claTag) {
		this.pessoas = pessoas;
		this.contas = contas;
		this.observacoes = observacoes;
		this.guerras = guerras;
		this.raides = raides;
		this.retratos = retratos;
		this.sorteados = sorteados;
		this.alertas = alertas;
		this.clash = clash;
		this.relogio = relogio;
		this.claTag = claTag;
	}

	@Transactional(readOnly = true)
	public MembrosResponse listar() {
		List<Conta> todas = contas.findByClaTag(claTag).stream()
				.sorted(Comparator.comparing(Conta::getCv).reversed().thenComparing(Conta::getNome)).toList();
		Map<UUID, List<Conta>> porPessoa = todas.stream().filter(c -> c.getPessoaId() != null)
				.collect(Collectors.groupingBy(Conta::getPessoaId));
		Alertas atuais = alertas.atuais();
		Collator ordem = Collator.getInstance(Locale.of("pt", "BR"));
		return new MembrosResponse(
				pessoas.findAll().stream().sorted(Comparator.comparing(Pessoa::getNome, ordem))
						.map(p -> responder(p, porPessoa.getOrDefault(p.getId(), List.of()), atuais)).toList(),
				todas.stream().filter(c -> c.isNoCla() && c.getPessoaId() == null).map(ContaResponse::de).toList());
	}

	@Transactional(readOnly = true)
	public FichaResponse ficha(UUID id) {
		Pessoa pessoa = buscar(id);
		List<Conta> dela = contas.findByPessoaIdOrderByCvDescNomeAsc(id);
		// shortcut: lê todas as guerras e raides guardadas a cada abertura; filtrar no banco se passar de alguns milhares.
		return new FichaResponse(responder(pessoa, dela, alertas.atuais()),
				observacoes.findByPessoaIdOrderByCriadaEmDesc(id).stream().map(ObservacaoResponse::de).toList(),
				Historico.de(dela, guerras.findByNossaTrueOrderByFimDesc(), raides.findByComMembrosTrueOrderByInicioDesc(),
						retratos::findByContaTagOrderByColetadoEmAsc, relogio.getZone()));
	}

	public PessoaResponse criar(PessoaRequest request) {
		Pessoa pessoa = new Pessoa();
		preencher(pessoa, request);
		return responder(pessoas.save(pessoa), List.of(), null);
	}

	public void editar(UUID id, PessoaRequest request) {
		preencher(buscar(id), request);
	}

	/** Apaga os dados pessoais. As contas ficam, sem dono, com o histórico do jogo (chaves estrangeiras da V2). */
	public void apagar(UUID id) {
		Pessoa pessoa = buscar(id);
		sorteados.apagarDadosPessoais(id);
		pessoas.delete(pessoa);
	}

	public void vincular(UUID id, String tagDigitada) {
		Pessoa pessoa = buscar(id);
		String tag = normalizarTag(tagDigitada);
		Conta conta = contas.findById(tag).orElseGet(() -> buscarForaDoCla(tag));
		if (conta.getPessoaId() != null && !conta.getPessoaId().equals(id)) {
			throw new RegraDeNegocioException(
					"A conta " + conta.getNome() + " já é de " + buscar(conta.getPessoaId()).getNome());
		}
		conta.setPessoaId(id);
		contas.save(conta);
		if (pessoa.getContaPrincipal() == null) {
			pessoa.setContaPrincipal(tag);
		}
	}

	public void desvincular(UUID id, String tag) {
		Pessoa pessoa = buscar(id);
		contaDaPessoa(id, tag).setPessoaId(null);
		if (tag.equals(pessoa.getContaPrincipal())) {
			pessoa.setContaPrincipal(contas.findByPessoaIdOrderByCvDescNomeAsc(id).stream().map(Conta::getTag)
					.filter(t -> !t.equals(tag)).findFirst().orElse(null));
		}
	}

	public void tornarPrincipal(UUID id, String tag) {
		buscar(id).setContaPrincipal(contaDaPessoa(id, tag).getTag());
	}

	public void anotar(UUID id, String texto) {
		Observacao observacao = new Observacao();
		observacao.setPessoaId(buscar(id).getId());
		observacao.setCriadaEm(Instant.now(relogio));
		observacao.setTexto(texto.strip());
		observacoes.save(observacao);
	}

	private Pessoa buscar(UUID id) {
		return pessoas.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pessoa não encontrada"));
	}

	private Conta contaDaPessoa(UUID id, String tag) {
		return contas.findById(tag).filter(c -> id.equals(c.getPessoaId()))
				.orElseThrow(() -> new RegraDeNegocioException("Essa conta não está vinculada a esta pessoa"));
	}

	private Conta buscarForaDoCla(String tag) {
		JsonNode perfil;
		try {
			perfil = clash.buscar("/players/{tag}", tag)
					.orElseThrow(() -> new RegraDeNegocioException("Nenhuma conta do jogo com a tag " + tag));
		}
		catch (ClashApiException e) {
			throw new RegraDeNegocioException(e.getMessage());
		}
		// Se entrar no clã depois, a coleta reconhece a tag e completa o cadastro.
		Conta conta = new Conta();
		conta.setTag(tag);
		conta.setClaTag(claTag);
		conta.setNome(perfil.path("name").asString());
		conta.setCv(perfil.path("townHallLevel").asInt());
		return conta;
	}

	private PessoaResponse responder(Pessoa pessoa, List<Conta> dela, Alertas atuais) {
		List<Conta> noCla = dela.stream().filter(Conta::isNoCla).toList();
		boolean saiu = noCla.isEmpty() && !dela.isEmpty();
		LocalDate hoje = LocalDate.now(relogio);
		LocalDate ausenteAte = pessoa.ausenteAte(hoje);
		Situacao situacao = saiu ? Situacao.EX_MEMBRO : ausenteAte != null ? Situacao.AUSENTE : Situacao.ATIVO;
		return new PessoaResponse(pessoa.getId(), pessoa.getNome(), pessoa.getWhatsapp(), situacao, ausenteAte,
				noCla.stream().map(Conta::getCargo).max(Comparator.comparing(MembrosService.CARGOS::indexOf)).orElse(null),
				noCla.stream().map(Conta::getEntrouEm).min(Comparator.naturalOrder()).orElse(null),
				saiu ? dela.stream().map(Conta::getSaiuEm).filter(Objects::nonNull).max(Comparator.naturalOrder()).orElse(null)
						: null,
				pessoa.getSaidaMotivo(), pessoa.getAceitaDeVolta(), pessoa.getContaPrincipal(),
				dela.stream().map(ContaResponse::de).toList(), atuais == null ? List.of() : atuais.de(pessoa, dela, hoje));
	}

	private static void preencher(Pessoa pessoa, PessoaRequest request) {
		pessoa.setNome(request.nome().strip());
		pessoa.setWhatsapp(normalizarWhatsapp(request.whatsapp()));
		pessoa.setAusenteAte(request.ausenteAte());
		pessoa.setSaidaMotivo(request.saidaMotivo() == null || request.saidaMotivo().isBlank() ? null
				: request.saidaMotivo().strip());
		pessoa.setAceitaDeVolta(request.aceitaDeVolta());
	}

	static String normalizarWhatsapp(String digitado) {
		if (digitado == null || digitado.isBlank()) {
			return null;
		}
		String digitos = digitado.replaceAll("\\D", "");
		boolean comPais = digitado.strip().startsWith("+");
		if (!comPais && (digitos.length() == 10 || digitos.length() == 11)) {
			return "55" + digitos;
		}
		if (digitos.length() < (comPais ? 8 : 12) || digitos.length() > 15) {
			throw new RegraDeNegocioException("WhatsApp inválido: use DDD e número, ou + e o código do país");
		}
		return digitos;
	}

	/** Aceita sem "#", em minúsculas e com a letra O no lugar do zero, que as tags nunca usam. */
	static String normalizarTag(String digitada) {
		String tag = "#" + digitada.strip().toUpperCase(Locale.ROOT).replace("#", "").replace('O', '0');
		if (!tag.matches("#[0289PYLQGRJCUV]{3,12}")) {
			throw new RegraDeNegocioException("Tag inválida: copie do perfil do jogador, como #2CG08P8PP");
		}
		return tag;
	}
}
