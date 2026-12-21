package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "mudanca")
@Getter
@Setter
@NoArgsConstructor
public class Mudanca {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String claTag;

	private String contaTag;

	private Instant detectadaEm;

	@Enumerated(EnumType.STRING)
	private TipoMudanca tipo;

	private String de;

	private String para;
}
