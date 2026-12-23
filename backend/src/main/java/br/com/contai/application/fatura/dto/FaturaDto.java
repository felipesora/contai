package br.com.contai.application.fatura.dto;

import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/**
 * Uma fatura com os itens, do mais novo para o mais antigo.
 *
 * @param creditoAnterior o que sobrou da fatura anterior, nunca negativo
 * @param total os itens mais o crédito da anterior
 * @param quitadaNaFatura o mês da fatura paga que quitou esta junto; nulo nas outras
 * @param pagamento nulo se não foi paga
 */
public record FaturaDto(
        UUID cartaoId,
        YearMonth mesReferencia,
        SituacaoFatura situacao,
        LocalDate fechamento,
        boolean fechamentoAjustado,
        LocalDate vencimento,
        boolean vencimentoAjustado,
        BigDecimal creditoAnterior,
        BigDecimal total,
        YearMonth quitadaNaFatura,
        Pagamento pagamento,
        List<Item> itens) {

    public record Pagamento(UUID lancamentoId, LocalDate data, Conta conta) {}

    /** A que pagou, que pode não ser a do cartão e pode estar arquivada. */
    public record Conta(UUID id, String nome, boolean arquivada) {}

    /**
     * @param parcelasAnteriores as da compra original que vieram antes: a tela soma nas duas para mostrar "7 de 10"
     * @param valor o da parcela desta fatura
     * @param valorDaCompra o total das parcelas que estão no app
     * @param primeiraFatura e {@code faturaEscolhida} são para editar a compra sem perder a escolha da pessoa
     */
    public record Item(
            UUID compraId,
            TipoCompra tipo,
            LocalDate data,
            String descricao,
            int parcela,
            int parcelas,
            int parcelasAnteriores,
            BigDecimal valor,
            BigDecimal valorDaCompra,
            Categoria categoria,
            YearMonth primeiraFatura,
            boolean faturaEscolhida) {}

    /** Pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {}
}
