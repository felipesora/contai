package br.com.contai.api.lancamento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.lancamento.dto.LancamentoDoMesDto;
import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Item de {@code GET /api/lancamentos/do-mes}. Na transferência, {@code conta} é a origem, {@code contaDestino} é o
 * destino e {@code valor} é positivo; nos outros tipos, {@code contaDestino} é null e o valor tem sinal.
 *
 * <p>{@code natureza} é só da transferência que envolve um produto. {@code produtoId} vem também na receita e na despesa
 * antigas de um produto. {@code incluidoNoSaldoDaConta} acompanha a {@code natureza}: diz se o dinheiro já estava no
 * saldo informado da conta comum.
 */
public record LancamentoDoMesResponse(
        UUID id,
        UUID transferenciaId,
        TipoLancamento tipo,
        NaturezaDaTransferencia natureza,
        UUID produtoId,
        Boolean incluidoNoSaldoDaConta,
        String valor,
        LocalDate data,
        String descricao,
        Conta conta,
        Conta contaDestino,
        Categoria categoria) {

    public record Conta(UUID id, String nome, boolean arquivada) {}

    /** Só em receita e despesa, e pode estar arquivada. Null é "Sem categoria". */
    public record Categoria(UUID id, String nome) {}

    public static LancamentoDoMesResponse de(LancamentoDoMesDto item) {
        return new LancamentoDoMesResponse(
                item.id(),
                item.transferenciaId(),
                item.tipo(),
                item.natureza(),
                item.produtoId(),
                item.incluidoNoSaldoDaConta(),
                ValorMonetario.escrever(item.valor()),
                item.data(),
                item.descricao(),
                conta(item.conta()),
                conta(item.contaDestino()),
                item.categoria() == null
                        ? null
                        : new Categoria(item.categoria().id(), item.categoria().nome()));
    }

    private static Conta conta(LancamentoDoMesDto.Conta conta) {
        return conta == null ? null : new Conta(conta.id(), conta.nome(), conta.arquivada());
    }
}
