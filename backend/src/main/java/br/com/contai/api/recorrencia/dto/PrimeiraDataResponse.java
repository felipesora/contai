package br.com.contai.api.recorrencia.dto;

import br.com.contai.domain.recorrencia.model.PrimeiraOcorrencia;
import java.time.LocalDate;
import java.time.YearMonth;

/** {@code {"mesReferencia":"2026-12","data":"2026-12-04","jaPassou":true}}. */
public record PrimeiraDataResponse(YearMonth mesReferencia, LocalDate data, boolean jaPassou) {

    public static PrimeiraDataResponse de(PrimeiraOcorrencia primeira) {
        return new PrimeiraDataResponse(primeira.mesReferencia(), primeira.data(), primeira.jaPassou());
    }
}
