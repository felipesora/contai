package br.com.contai.api.cartao.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.fatura.dto.CompraPagaDto;
import br.com.contai.domain.cartao.model.TipoCompra;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * {@code valor} é o da parcela, com sinal: o estorno é positivo. {@code conta} é a que pagou a fatura.
 * {@code parcelasAnteriores} são as da compra original que vieram antes: somadas em {@code parcela} e em
 * {@code parcelas}, dão o número original, como "7 de 10".
 */
public record CompraPagaResponse(
        UUID compraId,
        Cartao cartao,
        YearMonth mesFatura,
        TipoCompra tipo,
        LocalDate data,
        LocalDate dataPagamento,
        String descricao,
        int parcela,
        int parcelas,
        int parcelasAnteriores,
        String valor,
        Conta conta,
        Categoria categoria) {

    /** Pode estar arquivado. */
    public record Cartao(UUID id, String nome) {}

    /** Pode estar arquivada. */
    public record Conta(UUID id, String nome, boolean arquivada) {}

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {

        static Categoria de(CompraPagaDto.Categoria categoria) {
            return categoria == null ? null : new Categoria(categoria.id(), categoria.nome());
        }
    }

    public static CompraPagaResponse de(CompraPagaDto paga) {
        CompraPagaDto.Conta conta = paga.conta();
        return new CompraPagaResponse(
                paga.compraId(),
                new Cartao(paga.cartao().id(), paga.cartao().nome()),
                paga.mesFatura(),
                paga.tipo(),
                paga.data(),
                paga.dataPagamento(),
                paga.descricao(),
                paga.parcela(),
                paga.parcelas(),
                paga.parcelasAnteriores(),
                ValorMonetario.escrever(paga.valor()),
                new Conta(conta.id(), conta.nome(), conta.arquivada()),
                Categoria.de(paga.categoria()));
    }
}
