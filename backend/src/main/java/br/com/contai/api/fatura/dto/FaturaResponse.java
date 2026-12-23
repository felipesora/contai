package br.com.contai.api.fatura.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.fatura.dto.FaturaDto;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Os itens vêm do mais novo para o mais antigo. {@code creditoAnterior} é o que sobrou da fatura anterior, nunca
 * negativo, e já está no {@code total}. {@code quitadaNaFatura} é o mês da fatura paga que quitou esta junto: com ele, a
 * fatura não muda mais. {@code pagamento} é nulo se a fatura não foi paga.
 */
public record FaturaResponse(
        UUID cartaoId,
        YearMonth mesReferencia,
        SituacaoFatura situacao,
        LocalDate fechamento,
        boolean fechamentoAjustado,
        LocalDate vencimento,
        boolean vencimentoAjustado,
        String creditoAnterior,
        String total,
        YearMonth quitadaNaFatura,
        Pagamento pagamento,
        List<Item> itens) {

    public record Pagamento(UUID lancamentoId, LocalDate data, Conta conta) {

        static Pagamento de(FaturaDto.Pagamento pagamento) {
            if (pagamento == null) {
                return null;
            }
            FaturaDto.Conta conta = pagamento.conta();
            Conta quePagou = new Conta(conta.id(), conta.nome(), conta.arquivada());
            return new Pagamento(pagamento.lancamentoId(), pagamento.data(), quePagou);
        }
    }

    /** A que pagou a fatura. Pode estar arquivada. */
    public record Conta(UUID id, String nome, boolean arquivada) {}

    /**
     * {@code valor} é o da parcela desta fatura, e {@code valorDaCompra}, o total das que estão no app.
     * {@code parcelasAnteriores} são as da compra original que vieram antes: somadas em {@code parcela} e em
     * {@code parcelas}, dão o número original, como "7 de 10". {@code primeiraFatura} e {@code faturaEscolhida} são
     * para editar a compra sem perder a fatura que a pessoa escolheu.
     */
    public record Item(
            UUID compraId,
            TipoCompra tipo,
            LocalDate data,
            String descricao,
            int parcela,
            int parcelas,
            int parcelasAnteriores,
            String valor,
            String valorDaCompra,
            Categoria categoria,
            YearMonth primeiraFatura,
            boolean faturaEscolhida) {

        static Item de(FaturaDto.Item item) {
            return new Item(
                    item.compraId(),
                    item.tipo(),
                    item.data(),
                    item.descricao(),
                    item.parcela(),
                    item.parcelas(),
                    item.parcelasAnteriores(),
                    ValorMonetario.escrever(item.valor()),
                    ValorMonetario.escrever(item.valorDaCompra()),
                    Categoria.de(item.categoria()),
                    item.primeiraFatura(),
                    item.faturaEscolhida());
        }
    }

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {

        static Categoria de(FaturaDto.Categoria categoria) {
            return categoria == null ? null : new Categoria(categoria.id(), categoria.nome());
        }
    }

    public static FaturaResponse de(FaturaDto fatura) {
        return new FaturaResponse(
                fatura.cartaoId(),
                fatura.mesReferencia(),
                fatura.situacao(),
                fatura.fechamento(),
                fatura.fechamentoAjustado(),
                fatura.vencimento(),
                fatura.vencimentoAjustado(),
                ValorMonetario.escrever(fatura.creditoAnterior()),
                ValorMonetario.escrever(fatura.total()),
                fatura.quitadaNaFatura(),
                Pagamento.de(fatura.pagamento()),
                fatura.itens().stream().map(Item::de).toList());
    }
}
