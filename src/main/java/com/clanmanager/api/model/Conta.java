package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "conta")
@Getter
@Setter
@NoArgsConstructor
public class Conta {

	@Id
	private String tag;

	private String claTag;

	private String nome;

	private String cargo;

	private int cv;

	private boolean noCla;

	private Instant entrouEm;

	private Instant saiuEm;

	private UUID pessoaId;
}
