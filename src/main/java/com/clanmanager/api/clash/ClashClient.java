package com.clanmanager.api.clash;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

import java.util.Optional;

@Component
public class ClashClient {

	private final RestClient http;

	public ClashClient(RestClient.Builder builder, @Value("${clanmanager.clash.url}") String url,
			@Value("${clanmanager.clash.token}") String token) {
		this.http = builder.baseUrl(url).defaultHeaders(h -> h.setBearerAuth(token)).build();
	}

	/** Vazio quando a API responde 404. As tags entram como variáveis da URI, que codifica o "#". */
	public Optional<JsonNode> buscar(String caminho, Object... variaveis) {
		try {
			return Optional.ofNullable(http.get().uri(caminho, variaveis).retrieve().body(JsonNode.class));
		}
		catch (HttpClientErrorException.NotFound e) {
			return Optional.empty();
		}
		catch (RestClientResponseException e) {
			throw new ClashApiException(explicar(e));
		}
		catch (RestClientException e) {
			throw new ClashApiException("Sem resposta da API do Clash; confira a internet");
		}
	}

	private static String explicar(RestClientResponseException e) {
		return switch (e.getStatusCode().value()) {
			case 403 -> e.getResponseBodyAsString().contains("invalidIp")
					? "A chave não aceita o IP atual da sua internet; crie outra em developer.clashofclans.com e atualize o .env"
					: "Acesso negado: chave inválida ou registro de guerra privado";
			case 429 -> "Limite de consultas da API do Clash atingido; a próxima coleta tenta de novo";
			case 503 -> "O Clash of Clans está em manutenção";
			default -> "A API do Clash respondeu com erro " + e.getStatusCode().value();
		};
	}
}
