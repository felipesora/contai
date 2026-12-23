package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Um item dos lançamentos do mês de todas as contas. Receita e despesa têm o valor com sinal, como no extrato. A
 * transferência é um item só: {@code id} é o da linha de saída, {@code conta} é a origem, {@code contaDestino} é o
 * destino e {@code valor} é positivo.
 *
 * <p>{@code produtoId} é o produto envolvido: também numa receita ou despesa de antes da ADR 0030, porque a tela não
 * oferece editar.
 *
 * <p>{@code incluidoNoSaldoDaConta} só vem com {@code natureza}: é a resposta gravada na linha da conta comum.
 */
public record LancamentoDoMesDto(
        UUID id,
        UUID transferenciaId,
        TipoLancamento tipo,
        NaturezaDaTransferencia natureza,
        UUID produtoId,
        Boolean incluidoNoSaldoDaConta,
        BigDecimal valor,
        LocalDate data,
        String descricao,
        Conta conta,
        Conta contaDestino,
        CategoriaDoLancamentoDto categoria) {

    /** Pode estar arquivada: o lançamento antigo continua no mês. */
    public record Conta(UUID id, String nome, boolean arquivada) {

        public static Conta de(br.com.contai.domain.conta.model.Conta conta) {
            return new Conta(conta.getId(), conta.getNome(), conta.isArquivada());
        }
    }
}
