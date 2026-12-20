package br.com.contai.application.painel.dto;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.painel.model.Vencimento;
import java.util.UUID;

/** Uma linha dos próximos vencimentos, com os nomes de conta, cartão e categoria. Os três podem ser nulos. */
public record VencimentoDto(
        Vencimento vencimento, ContaDoVencimento conta, CartaoDoVencimento cartao, CategoriaDoVencimento categoria) {

    /** {@code arquivada} porque a tela avisa antes de confirmar numa conta arquivada. */
    public record ContaDoVencimento(UUID id, String nome, boolean arquivada) {

        public static ContaDoVencimento de(Conta conta) {
            return conta == null ? null : new ContaDoVencimento(conta.getId(), conta.getNome(), conta.isArquivada());
        }
    }

    public record CartaoDoVencimento(UUID id, String nome) {

        public static CartaoDoVencimento de(Cartao cartao) {
            return cartao == null ? null : new CartaoDoVencimento(cartao.getId(), cartao.getNome());
        }
    }

    public record CategoriaDoVencimento(UUID id, String nome) {

        public static CategoriaDoVencimento de(Categoria categoria) {
            return categoria == null ? null : new CategoriaDoVencimento(categoria.getId(), categoria.getNome());
        }
    }
}
