package br.com.contai.api.recorrencia.dto;

import br.com.contai.application.recorrencia.dto.PrevistosDto;
import java.util.List;

/**
 * {@code atrasados}: de qualquer mês, do mais antigo para o mais novo, iguais para qualquer {@code mes} pedido.
 * {@code doMes}: o resto do mês pedido, por data.
 */
public record PrevistosResponse(List<PrevistoResponse> atrasados, List<PrevistoResponse> doMes) {

    public static PrevistosResponse de(PrevistosDto previstos) {
        return new PrevistosResponse(
                previstos.atrasados().stream().map(PrevistoResponse::de).toList(),
                previstos.doMes().stream().map(PrevistoResponse::de).toList());
    }
}
