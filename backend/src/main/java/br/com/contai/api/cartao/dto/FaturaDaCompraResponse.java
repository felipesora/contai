package br.com.contai.api.cartao.dto;

import br.com.contai.application.cartao.dto.FaturaDaCompraDto;
import java.util.List;

/** Se {@code sugerida} não está em {@code opcoes}, a compra nessa data precisa de outra fatura ou não é aceita. */
public record FaturaDaCompraResponse(ResumoDaFaturaResponse sugerida, List<ResumoDaFaturaResponse> opcoes) {

    public static FaturaDaCompraResponse de(FaturaDaCompraDto dto) {
        List<ResumoDaFaturaResponse> opcoes =
                dto.opcoes().stream().map(ResumoDaFaturaResponse::de).toList();
        return new FaturaDaCompraResponse(ResumoDaFaturaResponse.de(dto.sugerida()), opcoes);
    }
}
