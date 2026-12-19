package br.com.contai.api.recorrencia.dto;

import java.time.LocalDate;

/** {@code {"data":"2027-01-11"}}. Nula, ou sem o campo, volta para a regra. */
public record AjustarDataRequest(LocalDate data) {}
