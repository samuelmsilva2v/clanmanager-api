package com.clanmanager.api.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Os números ajustáveis dos alertas e do sorteio: uma linha só, criada na V3. */
@Entity
@Table(name = "regras")
@Getter
@Setter
@NoArgsConstructor
public class Regras {

	public static final int ID = 1;

	@Id
	@JsonIgnore
	private int id = ID;

	@Min(0)
	@Max(10000)
	private int jogosMinimo;

	@Min(0)
	@Max(6)
	private int ataquesNaRaide;

	@Min(0)
	@Max(100000)
	private int doacoesNoMes;

	@Min(0)
	@Max(365)
	private int diasNoCla;

	@Min(1)
	@Max(365)
	private int diasSemAtividade;
}
