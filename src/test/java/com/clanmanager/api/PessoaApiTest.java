package com.clanmanager.api;

import com.clanmanager.api.clash.ClashClient;
import com.clanmanager.api.model.Conta;
import com.clanmanager.api.repository.ContaRepository;
import com.clanmanager.api.repository.ObservacaoRepository;
import com.jayway.jsonpath.JsonPath;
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
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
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
class PessoaApiTest {

	@MockitoBean
	ClashClient clash;
	@Autowired
	ContaRepository contas;
	@Autowired
	ObservacaoRepository observacoes;
	@Autowired
	EntityManager em;
	@Autowired
	MockMvc mvc;

	@BeforeEach
	void contasNoCla() {
		conta("#2PP", "Forte", 16, "member");
		conta("#2QQ", "Mini", 12, "coLeader");
	}

	@Test
	void contaVinculadaSaiDaListaSemDonoEAPrimeiraViraPrincipal() throws Exception {
		mvc.perform(get("/api/pessoas")).andExpect(jsonPath("$.semDono.length()").value(2));
		String id = criar("Ana", "(11) 98412-3390");
		vincular(id, "2pp").andExpect(status().isNoContent());
		vincular(id, "#2QQ").andExpect(status().isNoContent());
		mvc.perform(get("/api/pessoas")).andExpect(jsonPath("$.semDono").isEmpty())
				.andExpect(jsonPath("$.pessoas[0].contaPrincipal").value("#2PP"))
				.andExpect(jsonPath("$.pessoas[0].cargo").value("coLeader"))
				.andExpect(jsonPath("$.pessoas[0].whatsapp").value("5511984123390"))
				.andExpect(jsonPath("$.pessoas[0].situacao").value("ATIVO"));

		mvc.perform(delete("/api/pessoas/{id}/contas/{tag}", id, "#2PP")).andExpect(status().isNoContent());
		ficha(id).andExpect(jsonPath("$.pessoa.contaPrincipal").value("#2QQ"));
		enviar(put("/api/pessoas/{id}/conta-principal", id), "{\"tag\":\"#2PP\"}").andExpect(status().isUnprocessableContent());
	}

	@Test
	void contaDeOutraPessoaNaoPodeSerVinculada() throws Exception {
		vincular(criar("Ana", ""), "#2PP");
		vincular(criar("Beto", ""), "#2PP").andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value("A conta Forte já é de Ana"));
	}

	@Test
	void contaDeForaDoClaVemDaApiDoJogo() throws Exception {
		String id = criar("Ana", null);
		when(clash.buscar("/players/{tag}", "#2YY")).thenReturn(
				Optional.of(JsonMapper.shared().readTree("{\"name\":\"Longe\",\"townHallLevel\":9}")));
		vincular(id, "#2YY").andExpect(status().isNoContent());
		ficha(id).andExpect(jsonPath("$.pessoa.contas[0].nome").value("Longe"))
				.andExpect(jsonPath("$.pessoa.contas[0].noCla").value(false));
		when(clash.buscar("/players/{tag}", "#2VV")).thenReturn(Optional.empty());
		vincular(id, "#2VV").andExpect(status().isUnprocessableContent());
		vincular(id, "abc!").andExpect(status().isUnprocessableContent());
	}

	@Test
	void situacaoVemDaAusenciaEDasContasNoCla() throws Exception {
		String id = criar("Ana", null);
		vincular(id, "#2PP");
		LocalDate hoje = LocalDate.now();
		editar(id, hoje).andExpect(status().isNoContent());
		ficha(id).andExpect(jsonPath("$.pessoa.situacao").value("AUSENTE"));
		editar(id, hoje.minusDays(1));
		ficha(id).andExpect(jsonPath("$.pessoa.situacao").value("ATIVO"));

		Conta conta = contas.findById("#2PP").orElseThrow();
		conta.setNoCla(false);
		conta.setSaiuEm(Instant.now());
		ficha(id).andExpect(jsonPath("$.pessoa.situacao").value("EX_MEMBRO")).andExpect(jsonPath("$.pessoa.saiuEm").exists());
	}

	@Test
	void apagarRemoveOsDadosPessoaisEMantemAConta() throws Exception {
		String id = criar("Ana", null);
		vincular(id, "#2PP");
		enviar(post("/api/pessoas/{id}/observacoes", id), "{\"texto\":\"viaja muito\"}").andExpect(status().isNoContent());
		ficha(id).andExpect(jsonPath("$.observacoes[0].texto").value("viaja muito"));

		mvc.perform(delete("/api/pessoas/{id}", id)).andExpect(status().isNoContent());
		em.flush();
		em.clear();
		assertThat(observacoes.findAll()).isEmpty();
		assertThat(contas.findById("#2PP").orElseThrow().getPessoaId()).isNull();
		ficha(id).andExpect(status().isNotFound());
	}

	@Test
	void recusaNomeVazioEWhatsappInvalido() throws Exception {
		enviar(post("/api/pessoas"), "{\"nome\":\" \"}").andExpect(status().isBadRequest());
		enviar(post("/api/pessoas"), "{\"nome\":\"Ana\",\"whatsapp\":\"1234\"}").andExpect(status().isUnprocessableContent());
	}

	String criar(String nome, String whatsapp) throws Exception {
		String corpo = "{\"nome\":\"%s\",\"whatsapp\":%s}".formatted(nome, whatsapp == null ? null : '"' + whatsapp + '"');
		return JsonPath.read(enviar(post("/api/pessoas"), corpo).andExpect(status().isCreated()).andReturn().getResponse()
				.getContentAsString(), "$.id");
	}

	ResultActions vincular(String id, String tag) throws Exception {
		return enviar(post("/api/pessoas/{id}/contas", id), "{\"tag\":\"%s\"}".formatted(tag));
	}

	ResultActions editar(String id, LocalDate ausenteAte) throws Exception {
		return enviar(put("/api/pessoas/{id}", id), "{\"nome\":\"Ana\",\"ausenteAte\":\"%s\"}".formatted(ausenteAte));
	}

	ResultActions ficha(String id) throws Exception {
		return mvc.perform(get("/api/pessoas/{id}", id));
	}

	ResultActions enviar(MockHttpServletRequestBuilder pedido, String corpo) throws Exception {
		return mvc.perform(pedido.contentType(MediaType.APPLICATION_JSON).content(corpo));
	}

	void conta(String tag, String nome, int cv, String cargo) {
		Conta conta = new Conta();
		conta.setTag(tag);
		conta.setClaTag("#CLA");
		conta.setNome(nome);
		conta.setCv(cv);
		conta.setCargo(cargo);
		conta.setNoCla(true);
		conta.setEntrouEm(Instant.now());
		contas.save(conta);
	}
}
