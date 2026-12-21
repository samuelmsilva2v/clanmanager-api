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
@Table(name = "retrato")
@Getter
@Setter
@NoArgsConstructor
public class Retrato {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String contaTag;

	private Instant coletadoEm;

	private int doacoesTemporada;

	private int recebidasTemporada;

	private int trofeus;

	private int estrelasGuerra;

	private String preferenciaGuerra;

	private long doacoesTotal;

	private long jogosTotal;

	private long capitalSaqueadoTotal;

	private long capitalDoadoTotal;

	private long progresso;
}
