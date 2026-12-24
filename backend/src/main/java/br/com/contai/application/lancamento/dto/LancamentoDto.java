package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record LancamentoDto(
        UUID id,
        UUID contaId,
        TipoLancamento tipo,
        BigDecimal valor,
        LocalDate data,
        String descricao,
        UUID transferenciaId,
        boolean incluidoNoSaldoInicial,
        OutraContaDto outraConta,
        CategoriaDoLancamentoDto categoria,
        NaturezaDaTransferencia natureza,
        UUID produtoId) {

    /** Transferência: tem a outra conta e nunca tem categoria. {@code daConta} é o tipo da conta desta linha. */
    public static LancamentoDto de(Lancamento lancamento, TipoConta daConta, OutraContaDto outra) {
        boolean saiu = lancamento.getValor().signum() < 0;
        ProdutoDaTransferenciaDto produto = saiu
                ? ProdutoDaTransferenciaDto.entre(lancamento.getContaId(), daConta, outra.id(), outra.tipo())
                : ProdutoDaTransferenciaDto.entre(outra.id(), outra.tipo(), lancamento.getContaId(), daConta);
        return montar(lancamento, outra, null, produto);
    }

    /** Os outros tipos: nunca têm outra conta; a categoria pode ser nula. */
    public static LancamentoDto de(Lancamento lancamento, CategoriaDoLancamentoDto categoria) {
        return montar(lancamento, null, categoria, new ProdutoDaTransferenciaDto(null, null));
    }

    private static LancamentoDto montar(
            Lancamento lancamento,
            OutraContaDto outraConta,
            CategoriaDoLancamentoDto categoria,
            ProdutoDaTransferenciaDto produto) {
        return new LancamentoDto(
                lancamento.getId(),
                lancamento.getContaId(),
                lancamento.getTipo(),
                lancamento.getValor(),
                lancamento.getData(),
                lancamento.getDescricao(),
                lancamento.getTransferenciaId(),
                lancamento.isIncluidoNoSaldoInicial(),
                outraConta,
                categoria,
                produto.natureza(),
                produto.produtoId());
    }
}
