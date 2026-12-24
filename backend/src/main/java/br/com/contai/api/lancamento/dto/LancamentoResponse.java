package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.time.LocalDate;
import java.util.UUID;

/** {@code natureza} e {@code produtoId} são só da transferência que envolve um produto. */
public record LancamentoResponse(
        UUID id,
        UUID contaId,
        TipoLancamento tipo,
        String valor,
        LocalDate data,
        String descricao,
        UUID transferenciaId,
        boolean incluidoNoSaldoInicial,
        OutraConta outraConta,
        Categoria categoria,
        NaturezaDaTransferencia natureza,
        UUID produtoId) {

    /** Só em transferência: a conta da outra linha. Nos outros tipos vem null. */
    public record OutraConta(UUID id, String nome) {}

    /** Só em receita e despesa, e pode estar arquivada. Null é "Sem categoria"; transferência e saldo inicial nunca têm. */
    public record Categoria(UUID id, String nome) {}

    public static LancamentoResponse de(LancamentoDto lancamento) {
        return new LancamentoResponse(
                lancamento.id(),
                lancamento.contaId(),
                lancamento.tipo(),
                ValorMonetario.escrever(lancamento.valor()),
                lancamento.data(),
                lancamento.descricao(),
                lancamento.transferenciaId(),
                lancamento.incluidoNoSaldoInicial(),
                lancamento.outraConta() == null
                        ? null
                        : new OutraConta(
                                lancamento.outraConta().id(),
                                lancamento.outraConta().nome()),
                lancamento.categoria() == null
                        ? null
                        : new Categoria(
                                lancamento.categoria().id(),
                                lancamento.categoria().nome()),
                lancamento.natureza(),
                lancamento.produtoId());
    }
}
