package br.com.contai.api.painel.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.dto.VencimentoDto;
import br.com.contai.application.painel.dto.VencimentoDto.CartaoDoVencimento;
import br.com.contai.application.painel.dto.VencimentoDto.CategoriaDoVencimento;
import br.com.contai.application.painel.dto.VencimentoDto.ContaDoVencimento;
import br.com.contai.domain.painel.model.Vencimento;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Valor com sinal, como no resto da API: despesa e fatura negativas. {@code acao} diz qual rota a tela chama, com
 * {@code recorrenciaId} e {@code mesReferencia} na recorrência, ou {@code cartao.id} e {@code mesReferencia} na fatura.
 * {@code dataDaRegra} só vem na recorrência que a regra moveu para dia de banco.
 */
public record VencimentoResponse(
        String tipo,
        boolean atrasado,
        LocalDate data,
        String nome,
        String movimento,
        String valor,
        Conta conta,
        Cartao cartao,
        Categoria categoria,
        UUID recorrenciaId,
        String mesReferencia,
        String acao,
        LocalDate dataDaRegra) {

    public record Conta(UUID id, String nome, boolean arquivada) {

        static Conta de(ContaDoVencimento conta) {
            return conta == null ? null : new Conta(conta.id(), conta.nome(), conta.arquivada());
        }
    }

    public record Cartao(UUID id, String nome) {

        static Cartao de(CartaoDoVencimento cartao) {
            return cartao == null ? null : new Cartao(cartao.id(), cartao.nome());
        }
    }

    public record Categoria(UUID id, String nome) {

        static Categoria de(CategoriaDoVencimento categoria) {
            return categoria == null ? null : new Categoria(categoria.id(), categoria.nome());
        }
    }

    public static VencimentoResponse de(VencimentoDto dto) {
        Vencimento v = dto.vencimento();
        return new VencimentoResponse(
                v.tipo().name(),
                v.atrasado(),
                v.data(),
                v.nome(),
                v.movimento().name(),
                ValorMonetario.escrever(v.valor()),
                Conta.de(dto.conta()),
                Cartao.de(dto.cartao()),
                Categoria.de(dto.categoria()),
                v.recorrenciaId(),
                v.mesReferencia().toString(),
                v.acao() == null ? null : v.acao().name(),
                v.dataDaRegra());
    }
}
