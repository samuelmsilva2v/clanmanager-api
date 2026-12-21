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
@Table(name = "sorteio_participante")
@Getter
@Setter
@NoArgsConstructor
public class SorteioParticipante {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private UUID sorteioId;

	private UUID pessoaId;

	private String nome;

	private String motivoInclusao;

	private boolean vencedor;
}
