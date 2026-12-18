package br.com.contai.domain.recorrencia.model;

import java.util.List;

/**
 * {@code atrasados}: de qualquer mês, do mais antigo para o mais novo, iguais para qualquer mês pedido.
 * {@code doMes}: o resto do mês pedido, por data; um atrasado não se repete aqui.
 */
public record Previstos(List<Previsto> atrasados, List<Previsto> doMes) {}
