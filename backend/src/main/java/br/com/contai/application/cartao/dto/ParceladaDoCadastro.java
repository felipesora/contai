package br.com.contai.application.cartao.dto;

import br.com.contai.domain.cartao.model.ParceladaInformada;

/** Compra parcelada informada junto com o cartão novo. {@code descricao} é opcional. */
public record ParceladaDoCadastro(String descricao, ParceladaInformada compra) {}
