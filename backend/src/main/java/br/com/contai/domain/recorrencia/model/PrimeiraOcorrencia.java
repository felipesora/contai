package br.com.contai.domain.recorrencia.model;

import java.time.LocalDate;
import java.time.YearMonth;

/**
 * A primeira ocorrência de uma recorrência que ainda vai ser criada: o mês de referência, a data pela regra e se essa
 * data já passou, caso em que ela nasce atrasada.
 */
public record PrimeiraOcorrencia(YearMonth mesReferencia, LocalDate data, boolean jaPassou) {}
