package br.com.contai.api.recorrencia.dto;

import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;
import jakarta.validation.constraints.NotNull;

/** Em que dia cai: {@code {"tipo": "DIA_UTIL", "numero": 5}}. O número é nulo no último dia do mês. */
public record RegraRequest(@NotNull TipoRegraDeData tipo, Integer numero) {

    /** Número fora do limite do tipo vira 422, pela validação de {@link RegraDeData} (ADR 0025). */
    public RegraDeData paraDominio() {
        return new RegraDeData(tipo, numero);
    }
}
