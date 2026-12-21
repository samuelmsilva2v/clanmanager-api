package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "guerra")
@Getter
@Setter
@NoArgsConstructor
public class Guerra {

	@Id
	private String id;

	private String claTag;

	private String temporada;

	private boolean nossa;

	private String estado;

	private Instant inicio;

	private Instant fim;

	private Instant atualizadoEm;

	private String dados;
}
