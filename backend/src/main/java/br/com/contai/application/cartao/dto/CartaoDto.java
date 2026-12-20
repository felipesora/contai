package br.com.contai.application.cartao.dto;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.util.UUID;

/** O cartão com o nome da conta para a tela. A conta pode estar arquivada. */
public record CartaoDto(
        UUID id,
        String nome,
        boolean arquivado,
        RegraDeData fechamento,
        RegraDeData vencimento,
        Conta conta,
        BigDecimal limite) {

    public record Conta(UUID id, String nome, boolean arquivada) {}

    public static CartaoDto de(Cartao cartao, br.com.contai.domain.conta.model.Conta conta) {
        return new CartaoDto(
                cartao.getId(),
                cartao.getNome(),
                cartao.isArquivado(),
                cartao.getRegras().fechamento(),
                cartao.getRegras().vencimento(),
                new Conta(conta.getId(), conta.getNome(), conta.isArquivada()),
                cartao.getLimite());
    }
}
