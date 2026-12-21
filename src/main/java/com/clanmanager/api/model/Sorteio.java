package com.clanmanager.api.model;

import jakarta.persistence.Entity;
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
@Table(name = "sorteio")
@Getter
@Setter
@NoArgsConstructor
public class Sorteio {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String claTag;

	private String mes;

	private int ordem;

	private Instant realizadoEm;

	private String motivo;
}
