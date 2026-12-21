package com.clanmanager.api;

import com.clanmanager.api.clash.ClashApiException;
import com.clanmanager.api.clash.ClashClient;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Guerra;
import com.clanmanager.api.model.Mudanca;
import com.clanmanager.api.model.Raide;
import com.clanmanager.api.model.TipoMudanca;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.GuerraRepository;
import com.clanmanager.api.repository.MudancaRepository;
import com.clanmanager.api.repository.RaideRepository;
import com.clanmanager.api.repository.RetratoRepository;
import com.clanmanager.api.service.ColetaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = { "clanmanager.coleta.automatica=false", "clanmanager.clash.token=x",
		"clanmanager.clash.cla=#CLA" })
@AutoConfigureMockMvc
@Import(BancoDeTeste.class)
@Transactional
class ColetaTest {

	static final String GUERRA = "/clans/{tag}/currentwar";
	static final String GRUPO = "/clans/{tag}/currentwar/leaguegroup";
	static final String GUERRA_CWL = "/clanwarleagues/wars/{tag}";
	static final String RAIDES = "/clans/{tag}/capitalraidseasons?limit=10";

	@MockitoBean
	ClashClient clash;
	@Autowired
	ColetaService service;
	@Autowired
	ContaRepository contas;
	@Autowired
	RetratoRepository retratos;
	@Autowired
	MudancaRepository mudancas;
	@Autowired
	GuerraRepository guerras;
	@Autowired
	RaideRepository raides;
	@Autowired
	MockMvc mvc;

	@BeforeEach
	void claSemEventos() {
		when(clash.buscar(anyString(), any(Object[].class))).thenReturn(Optional.empty());
		membros(membro("#A", "Ana", "leader"), membro("#B", "Beto", "member"));
		responder("/players/{tag}", "#A", perfil(100, 4000));
		responder("/players/{tag}", "#B", perfil(5, 0));
		responder(GUERRA, "#CLA", "{'state':'notInWar'}");
		responder(RAIDES, "#CLA", "{'items':[]}");
	}

	@Test
	void primeiraColetaNaoGeraMudancasERepetirNaoDuplicaRetratos() {
		assertThat(service.coletar().getErros()).isNull();
		service.coletar();
		assertThat(contas.findByClaTag("#CLA")).hasSize(2);
		assertThat(mudancas.findAll()).isEmpty();
		assertThat(retratos.findAll()).hasSize(2);

		responder("/players/{tag}", "#A", perfil(100, 5500));
		service.coletar();
		assertThat(retratos.findAll()).hasSize(3);
		assertThat(retratos.findFirstByContaTagOrderByColetadoEmDesc("#A").orElseThrow().getJogosTotal()).isEqualTo(5500);
	}

	@Test
	void registraEntradaSaidaVoltaCargoENome() {
		service.coletar();
		membros(membro("#B", "Betão", "admin"), membro("#C", "Caio", "member"));
		service.coletar();
		assertThat(mudancas.findAll()).extracting(Mudanca::getContaTag, Mudanca::getTipo).containsExactlyInAnyOrder(
				tuple("#A", TipoMudanca.SAIU), tuple("#B", TipoMudanca.NOME), tuple("#B", TipoMudanca.PROMOVIDO),
				tuple("#C", TipoMudanca.ENTROU));
		assertThat(contas.findById("#A").orElseThrow().getSaiuEm()).isNotNull();

		membros(membro("#A", "Ana", "member"), membro("#B", "Betão", "member"), membro("#C", "Caio", "member"));
		service.coletar();
		assertThat(mudancas.findAll()).hasSize(6).extracting(Mudanca::getTipo).contains(TipoMudanca.REBAIXADO);
		assertThat(contas.findById("#A").orElseThrow().isNoCla()).isTrue();
		assertThat(contas.findById("#A").orElseThrow().getSaiuEm()).isNull();
	}

	@Test
	void listaDeMembrosVaziaNaoViraSaidaEmMassa() {
		service.coletar();
		membros();
		assertThat(service.coletar().isSucesso()).isFalse();
		assertThat(contas.findByClaTag("#CLA")).hasSize(2).allMatch(Conta::isNoCla);
	}

	@Test
	void guerraEAtualizadaNaMesmaLinha() {
		responder(GUERRA, "#CLA", guerra("inWar", "'attacksPerMember':2,", "#CLA", "#X"));
		service.coletar();
		responder(GUERRA, "#CLA", guerra("warEnded", "'attacksPerMember':2,", "#CLA", "#X"));
		service.coletar();
		assertThat(guerras.findAll()).singleElement().satisfies(g -> {
			assertThat(g.getEstado()).isEqualTo("warEnded");
			assertThat(g.getFim()).isEqualTo(Instant.parse("2026-12-22T08:06:20Z"));
			assertThat(g.isNossa()).isTrue();
		});
	}

	@Test
	void telaDaGuerraFicaVaziaAteHaverUmaEIgnoraACwl() throws Exception {
		responder(GRUPO, "#CLA", "{'season':'2027-01','rounds':[{'warTags':['#W1']}]}");
		responder(GUERRA_CWL, "#W1", guerra("inWar", "", "#CLA", "#X"));
		service.coletar();
		mvc.perform(get("/api/guerra")).andExpect(status().isNoContent());
		responder(GUERRA, "#CLA", guerra("warEnded", "'attacksPerMember':2,", "#CLA", "#X"));
		service.coletar();
		mvc.perform(get("/api/guerra")).andExpect(status().isOk()).andExpect(jsonPath("$.estado").value("ENCERRADA"));
	}

	@Test
	void cwlGuardaTodasAsGuerrasENaoBuscaDeNovoAsEncerradas() {
		responder(GRUPO, "#CLA", "{'season':'2027-01','rounds':[{'warTags':['#W1','#W2']},{'warTags':['#0']}]}");
		responder(GUERRA_CWL, "#W1", guerra("warEnded", "", "#X", "#CLA"));
		responder(GUERRA_CWL, "#W2", guerra("inWar", "", "#Y", "#Z"));
		service.coletar();
		service.coletar();
		assertThat(guerras.findAll()).extracting(Guerra::getId, Guerra::isNossa, Guerra::getTemporada)
				.containsExactlyInAnyOrder(tuple("#W1", true, "2027-01"), tuple("#W2", false, "2027-01"));
		verify(clash, times(1)).buscar(GUERRA_CWL, "#W1");
		verify(clash, times(2)).buscar(GUERRA_CWL, "#W2");
		verify(clash, never()).buscar(GUERRA_CWL, "#0");
	}

	@Test
	void raideAntigaSemMembrosNaoApagaOsParticipantesGuardados() {
		responder(RAIDES, "#CLA", raide("'members':[{'tag':'#A','attacks':6}],"));
		service.coletar();
		responder(RAIDES, "#CLA", raide(""));
		service.coletar();
		assertThat(raides.findAll()).singleElement().extracting(Raide::getDados).asString().contains("#A");
	}

	@Test
	void capitalEJogosRespondemComOQueFoiColetado() throws Exception {
		mvc.perform(get("/api/capital")).andExpect(status().isNoContent());
		mvc.perform(get("/api/jogos")).andExpect(status().isOk()).andExpect(jsonPath("$.edicoes").isEmpty());
		responder(RAIDES, "#CLA", raide("'members':[{'tag':'#A','name':'Ana','attacks':6}],"));
		service.coletar();
		responder("/players/{tag}", "#A", perfil(100, 5500));
		service.coletar();
		mvc.perform(get("/api/capital")).andExpect(jsonPath("$.raides[0].participantes[0].conta").value("Ana"));
		assertThat(retratos.totaisDosJogos()).extracting(v -> v.contaTag(), v -> v.total())
				.containsExactlyInAnyOrder(tuple("#A", 4000L), tuple("#A", 5500L), tuple("#B", 0L));
	}

	@Test
	void mudancasELigaRespondemComOQueFoiColetado() throws Exception {
		mvc.perform(get("/api/liga")).andExpect(jsonPath("$.temporadas").isEmpty());
		responder(GRUPO, "#CLA", "{'season':'2027-01','rounds':[{'warTags':['#W1']}]}");
		responder(GUERRA_CWL, "#W1", guerra("inWar", "", "#CLA", "#X"));
		service.coletar();
		membros(membro("#A", "Ana", "leader"), membro("#B", "Beto", "admin"));
		service.coletar();
		mvc.perform(get("/api/mudancas")).andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].tipo").value("PROMOVIDO")).andExpect(jsonPath("$[0].conta.nome").value("Beto"))
				.andExpect(jsonPath("$[0].de").value("member")).andExpect(jsonPath("$[0].para").value("admin"));
		mvc.perform(get("/api/liga")).andExpect(jsonPath("$.temporadas[0].dia").value(1));
	}

	@Test
	void falhaNaGuerraNaoImpedeARaideEApareceNaSituacao() throws Exception {
		when(clash.buscar(GUERRA, "#CLA")).thenThrow(new ClashApiException("fora do ar"));
		responder(RAIDES, "#CLA", raide(""));
		mvc.perform(post("/api/coleta")).andExpect(status().isOk()).andExpect(jsonPath("$.sucesso").value(false));
		assertThat(raides.findAll()).hasSize(1);
		mvc.perform(get("/api/coleta")).andExpect(jsonPath("$.ultima.erros[0]").value("Guerra: fora do ar"))
				.andExpect(jsonPath("$.ultimaComSucesso").isEmpty());
	}

	@Test
	void semAcessoAoClaParaNaPrimeiraConsulta() {
		when(clash.buscar("/clans/{tag}", "#CLA")).thenThrow(new ClashApiException("IP"));
		assertThat(service.coletar().getErros()).isEqualTo("Clã: IP");
		verify(clash, never()).buscar(GUERRA, "#CLA");
	}

	void membros(String... membros) {
		responder("/clans/{tag}", "#CLA", "{'memberList':[" + String.join(",", membros) + "]}");
	}

	static String membro(String tag, String nome, String cargo) {
		return "{'tag':'%s','name':'%s','role':'%s','townHallLevel':16}".formatted(tag, nome, cargo);
	}

	static String perfil(int doacoes, int jogos) {
		return """
				{'donations':%1$d,'donationsReceived':0,'trophies':0,'warStars':9,'warPreference':'in','achievements':[
				{'name':'Friend in Need','value':%1$d},{'name':'Games Champion','value':%2$d},
				{'name':'Aggressive Capitalism','value':1},{'name':'Most Valuable Clanmate','value':1}]}"""
				.formatted(doacoes, jogos);
	}

	static String guerra(String estado, String extra, String cla, String adversario) {
		return """
				{'state':'%s',%s'preparationStartTime':'20261220T090620.000Z','startTime':'20261221T080620.000Z',
				'endTime':'20261222T080620.000Z','clan':{'tag':'%s'},'opponent':{'tag':'%s'}}"""
				.formatted(estado, extra, cla, adversario);
	}

	static String raide(String membros) {
		return "{'items':[{%s'state':'ended','startTime':'20261218T070000.000Z','endTime':'20261221T070000.000Z'}]}"
				.formatted(membros);
	}

	void responder(String caminho, String tag, String json) {
		when(clash.buscar(caminho, tag)).thenReturn(Optional.of(JsonMapper.shared().readTree(json.replace('\'', '"'))));
	}
}
