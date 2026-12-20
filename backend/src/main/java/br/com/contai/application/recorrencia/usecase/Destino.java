package br.com.contai.application.recorrencia.usecase;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.conta.model.Conta;

/** Onde a recorrência cai. A Recorrencia confere que só um dos dois não é nulo. */
public record Destino(Conta conta, Cartao cartao) {}
