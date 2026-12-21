package br.com.contai.api.recorrencia.dto;

import br.com.contai.api.cartao.dto.CompraResponse;
import br.com.contai.api.lancamento.dto.LancamentoResponse;

/** O que a confirmação criou: um lançamento, na conta, ou uma compra, no cartão. O outro é nulo. */
public record ConfirmarPrevistoResponse(LancamentoResponse lancamento, CompraResponse compra) {}
