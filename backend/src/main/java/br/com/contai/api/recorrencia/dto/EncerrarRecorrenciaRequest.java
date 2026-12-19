package br.com.contai.api.recorrencia.dto;

import java.time.YearMonth;

/** {@code {"ultimoMes":"2027-03"}}: o último mês de referência, inclusive. Sem ele, o caso de uso responde 422. */
public record EncerrarRecorrenciaRequest(YearMonth ultimoMes) {}
