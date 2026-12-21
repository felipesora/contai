package br.com.contai.api.cartao.dto;

import java.util.UUID;

/** {@code categoriaId} ausente ou nulo deixa a compra "Sem categoria". */
public record TrocarCategoriaDaCompraRequest(UUID categoriaId) {}
