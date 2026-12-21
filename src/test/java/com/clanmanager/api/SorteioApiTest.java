package com.clanmanager.api;

import com.clanmanager.api.clash.ClashClient;
import com.clanmanager.api.model.Coleta;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.model.Pessoa;
import com.clanmanager.api.model.Regras;
import com.clanmanager.api.repository.ColetaRepository;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.PessoaRepository;
import com.clanmanager.api.repository.RegrasRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = { "clanmanager.coleta.automatica=false", "clanmanager.clash.token=x",
		"clanmanager.clash.cla=#CLA" })
@AutoConfigureMockMvc
@Import(BancoDeTeste.class)
@Transactional
class SorteioApiTest {

	@MockitoBean
	ClashClient clash;
	@MockitoBean
	Clock relogio;
	@Autowired
	ContaRepository contas;
	@Autowired
	PessoaRepository pessoas;
	@Autowired
	ColetaRepository coletas;
	@Autowired
	RegrasRepository regras;
	@Autowired
	EntityManager em;
	@Autowired
	MockMvc mvc;

	Pessoa lider;
	Pessoa ana;
	Pessoa beto;

	/** Sem guerra, raide nem Jogos, e com as regras zeradas, todos ficam em DECIDIR pelos Jogos sem coleta. */
	@BeforeEach
	void cla() {
		when(relogio.getZone()).thenReturn(ZoneOffset.UTC);
		agora("2027-01-31T12:00:00Z");
		coleta("2026-12-20T00:00:00Z");
		Regras zeradas = regras.findById(Regras.ID).orElseThrow();
		zeradas.setDoacoesNoMes(0);
		zeradas.setDiasNoCla(0);
		lider = pessoa("Samuel", "#L", "leader");
		ana = pessoa("Ana", "#A", "member");
		beto = pessoa("Beto", "#B", "member");
	}

	@Test
	void soPodeSortearNoUltimoDiaEComAlguemApto() throws Exception {
		sortear("2027-01", null).andExpect(jsonPath("$.detail").value("Ninguém está apto para o sorteio"));
		ajustar("2027-01", ana, true).andExpect(status().isNoContent());
		agora("2027-01-30T23:59:59Z");
		sortear("2027-01", null).andExpect(status().isUnprocessableContent());
		agora("2027-01-31T00:00:00Z");
		sortear("2027-01", null).andExpect(status().isNoContent());
		ver("2027-01").andExpect(jsonPath("$.realizados[0].vencedor").value("Ana"));
	}

	@Test
	void liderEUltimoGanhadorNaoParticipamNemComAjuste() throws Exception {
		ajustar("2027-01", lider, true);
		ajustar("2027-01", ana, true);
		sortear("2027-01", null).andExpect(status().isNoContent());
		ver("2027-01").andExpect(jsonPath("$.realizados[0].participantes.length()").value(1))
				.andExpect(jsonPath("$.candidatos[2].impedimento").value("Líder do clã não participa"));

		agora("2027-02-28T12:00:00Z");
		ajustar("2027-02", ana, true);
		ajustar("2027-02", beto, true);
		sortear("2027-02", null).andExpect(status().isNoContent());
		ver("2027-02").andExpect(jsonPath("$.realizados[0].vencedor").value("Beto"));
	}

	@Test
	void refazerExigeMotivoEGuardaOAnterior() throws Exception {
		ajustar("2027-01", ana, true);
		sortear("2027-01", null);
		sortear("2027-01", " ").andExpect(status().isUnprocessableContent());
		sortear("2027-01", "Ana já tem o passe").andExpect(status().isNoContent());
		ver("2027-01").andExpect(jsonPath("$.realizados.length()").value(2))
				.andExpect(jsonPath("$.realizados[0].motivo").value("Ana já tem o passe"))
				.andExpect(jsonPath("$.realizados[1].motivo").isEmpty());
	}

	@Test
	void ajusteExigeMotivoEPodeSerDesfeito() throws Exception {
		enviar(put("/api/sorteios/2027-01/ajustes/{id}", ana.getId()), "{\"incluir\":true,\"motivo\":\" \"}")
				.andExpect(status().isBadRequest());
		ajustar("2027-01", ana, true);
		ajustar("2027-01", ana, false);
		ver("2027-01").andExpect(jsonPath("$.candidatos[0].ajuste.incluir").value(false))
				.andExpect(jsonPath("$.candidatos[0].grupo").value("DECIDIR"));
		mvc.perform(delete("/api/sorteios/2027-01/ajustes/{id}", ana.getId())).andExpect(status().isNoContent());
		ver("2027-01").andExpect(jsonPath("$.candidatos[0].ajuste").isEmpty());
	}

	@Test
	void apagarAPessoaTiraONomeDosSorteios() throws Exception {
		ajustar("2027-01", ana, true);
		sortear("2027-01", null);
		mvc.perform(delete("/api/pessoas/{id}", ana.getId())).andExpect(status().isNoContent());
		ver("2027-01").andExpect(jsonPath("$.realizados[0].vencedor").value("Dados apagados"));
	}

	@Test
	void regrasSaoAjustaveisEValidadas() throws Exception {
		String corpo = "{\"jogosMinimo\":%d,\"ataquesNaRaide\":6,\"doacoesNoMes\":1,\"diasNoCla\":2,\"diasSemAtividade\":3}";
		enviar(put("/api/regras"), corpo.formatted(3000)).andExpect(status().isOk());
		mvc.perform(get("/api/regras")).andExpect(jsonPath("$.jogosMinimo").value(3000));
		mvc.perform(get("/api/jogos")).andExpect(jsonPath("$.minimo").value(3000));
		enviar(put("/api/regras"), corpo.formatted(-1)).andExpect(status().isBadRequest());
	}

	@Test
	void situacaoDaColetaMostraOsPeriodosParados() throws Exception {
		coletas.deleteAll();
		long agora = Instant.now().getEpochSecond();
		for (long atras : new long[] { 5 * 86400, 2 * 86400, 2 * 86400 - 3600 }) {
			coleta(Instant.ofEpochSecond(agora - atras).toString());
		}
		coletas.flush();
		mvc.perform(get("/api/coleta")).andExpect(jsonPath("$.lacunas.length()").value(1))
				.andExpect(jsonPath("$.lacunas[0].de").value(Instant.ofEpochSecond(agora - 5 * 86400).toString()));
	}

	void agora(String instante) {
		when(relogio.instant()).thenReturn(Instant.parse(instante));
	}

	ResultActions ver(String mes) throws Exception {
		em.flush();
		em.clear();
		return mvc.perform(get("/api/sorteios/{mes}", mes)).andExpect(status().isOk());
	}

	ResultActions sortear(String mes, String motivo) throws Exception {
		return enviar(post("/api/sorteios/{mes}", mes), motivo == null ? "{}" : "{\"motivo\":\"%s\"}".formatted(motivo));
	}

	ResultActions ajustar(String mes, Pessoa pessoa, boolean incluir) throws Exception {
		return enviar(put("/api/sorteios/{mes}/ajustes/{id}", mes, pessoa.getId()),
				"{\"incluir\":%s,\"motivo\":\"decisão\"}".formatted(incluir));
	}

	ResultActions enviar(MockHttpServletRequestBuilder pedido, String corpo) throws Exception {
		return mvc.perform(pedido.contentType(MediaType.APPLICATION_JSON).content(corpo));
	}

	void coleta(String quando) {
		Coleta coleta = new Coleta();
		coleta.setClaTag("#CLA");
		coleta.setInicio(Instant.parse(quando));
		coleta.setFim(Instant.parse(quando));
		coleta.setSucesso(true);
		coletas.save(coleta);
	}

	Pessoa pessoa(String nome, String tag, String cargo) {
		Pessoa pessoa = new Pessoa();
		pessoa.setNome(nome);
		pessoas.save(pessoa);
		Conta conta = new Conta();
		conta.setTag(tag);
		conta.setClaTag("#CLA");
		conta.setNome(nome);
		conta.setCargo(cargo);
		conta.setNoCla(true);
		conta.setEntrouEm(Instant.parse("2026-12-20T00:00:00Z"));
		conta.setPessoaId(pessoa.getId());
		contas.saveAndFlush(conta);
		return pessoa;
	}
}
