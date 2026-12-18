package br.com.contai.api.lancamento.dto;

import java.util.UUID;

/** {@code categoriaId} ausente ou nulo deixa o lançamento "Sem categoria". */
public record TrocarCategoriaRequest(UUID categoriaId) {}
