package com.clanmanager.api.domain;

import com.clanmanager.api.model.Guerra;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A resposta da API do jogo vista do nosso lado: na CWL, o nosso clã pode vir como "opponent". */
record DadosDaGuerra(JsonNode dados, JsonNode nos, JsonNode eles) {

	static DadosDaGuerra de(Guerra guerra) {
		JsonNode dados = JsonMapper.shared().readTree(guerra.getDados());
		boolean somosClan = guerra.getClaTag().equals(dados.path("clan").path("tag").asString());
		return new DadosDaGuerra(dados, dados.path(somosClan ? "clan" : "opponent"),
				dados.path(somosClan ? "opponent" : "clan"));
	}

	/** A CWL não traz "attacksPerMember": é um ataque por dia. */
	int ataquesPorConta() {
		return Math.max(1, dados.path("attacksPerMember").asInt());
	}
}
