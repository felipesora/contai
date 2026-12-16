package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.conta.model.Conta;
import java.util.UUID;

/** A conta da outra linha de uma transferência, para a tela dizer de onde veio ou para onde foi. */
public record OutraContaDto(UUID id, String nome) {

    public static OutraContaDto de(Conta conta) {
        return new OutraContaDto(conta.getId(), conta.getNome());
    }
}
