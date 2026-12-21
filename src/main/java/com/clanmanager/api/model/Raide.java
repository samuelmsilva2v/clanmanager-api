package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "raide")
@Getter
@Setter
@NoArgsConstructor
public class Raide {

	@Id
	private String id;

	private String claTag;

	private String estado;

	private Instant inicio;

	private Instant fim;

	private boolean comMembros;

	private Instant atualizadoEm;

	private String dados;
}
