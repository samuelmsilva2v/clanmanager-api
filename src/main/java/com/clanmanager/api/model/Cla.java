package com.clanmanager.api.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "cla")
@Getter
@Setter
@NoArgsConstructor
public class Cla {

	@Id
	private String tag;

	private Instant atualizadoEm;

	private String dados;
}
