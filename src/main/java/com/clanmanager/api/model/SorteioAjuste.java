package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "sorteio_ajuste")
@Getter
@Setter
@NoArgsConstructor
public class SorteioAjuste {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String mes;

	private UUID pessoaId;

	private boolean incluir;

	private String motivo;
}
