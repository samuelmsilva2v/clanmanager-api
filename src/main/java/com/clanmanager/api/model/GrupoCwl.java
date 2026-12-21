package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "grupo_cwl")
@Getter
@Setter
@NoArgsConstructor
public class GrupoCwl {

	@Id
	private String id;

	private String claTag;

	private String temporada;

	private Instant atualizadoEm;

	private String dados;
}
