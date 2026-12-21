package br.com.contai.api.conta.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.conta.dto.LancamentosDeHojeDto;

/** {@code total} com sinal, como no resto da API. */
public record LancamentosDeHojeResponse(int quantidade, String total) {

    public static LancamentosDeHojeResponse de(LancamentosDeHojeDto dto) {
        return new LancamentosDeHojeResponse(dto.quantidade(), ValorMonetario.escrever(dto.total()));
    }
}
