package com.clanmanager.api;

import com.clanmanager.api.clash.ClashApiException;
import com.clanmanager.api.clash.ClashClient;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ClashClientTest {

	RestClient.Builder builder = RestClient.builder();
	MockRestServiceServer servidor = MockRestServiceServer.bindTo(builder).build();
	ClashClient client = new ClashClient(builder, "https://clash.teste/v1", "segredo");

	@Test
	void codificaATagEEnviaAChave() {
		servidor.expect(requestTo("https://clash.teste/v1/clans/%23ABC")).andExpect(header("Authorization", "Bearer segredo"))
				.andRespond(withSuccess("{\"name\":\"X\"}", MediaType.APPLICATION_JSON));
		assertThat(client.buscar("/clans/{tag}", "#ABC").orElseThrow().path("name").asString()).isEqualTo("X");
	}

	@Test
	void naoEncontradoVemVazio() {
		servidor.expect(requestTo("https://clash.teste/v1/x")).andRespond(withStatus(HttpStatus.NOT_FOUND));
		assertThat(client.buscar("/x")).isEmpty();
	}

	@Test
	void ipTrocadoExplicaComoResolver() {
		servidor.expect(requestTo("https://clash.teste/v1/x")).andRespond(withStatus(HttpStatus.FORBIDDEN)
				.contentType(MediaType.APPLICATION_JSON).body("{\"reason\":\"accessDenied.invalidIp\"}"));
		assertThatThrownBy(() -> client.buscar("/x")).isInstanceOf(ClashApiException.class).hasMessageContaining("IP atual");
	}
}
