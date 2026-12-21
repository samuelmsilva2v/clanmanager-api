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
@Table(name = "coleta")
@Getter
@Setter
@NoArgsConstructor
public class Coleta {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String claTag;

	private Instant inicio;

	private Instant fim;

	private boolean sucesso;

	private String erros;
}
