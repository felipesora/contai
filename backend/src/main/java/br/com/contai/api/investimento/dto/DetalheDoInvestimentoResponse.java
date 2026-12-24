package br.com.contai.api.investimento.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Os mesmos campos do produto na lista, no mesmo nível do {@code historico}. */
public record DetalheDoInvestimentoResponse(@JsonUnwrapped InvestimentoResponse produto, List<Item> historico) {

    /**
     * {@code valor} nunca é negativo: o tipo diz o sentido. {@code variacao} só vem em VALOR, e {@code
     * incluidoNoSaldoDaConta}, em APLICACAO e RESGATE.
     */
    public record Item(
            DetalheDoInvestimentoDto.Tipo tipo,
            UUID id,
            UUID transferenciaId,
            LocalDate data,
            String valor,
            String variacao,
            String descricao,
            Boolean incluidoNoSaldoDaConta,
            Conta conta) {

        static Item de(DetalheDoInvestimentoDto.Item item) {
            return new Item(
                    item.tipo(),
                    item.id(),
                    item.transferenciaId(),
                    item.data(),
                    ValorMonetario.escrever(item.valor()),
                    ValorMonetario.escrever(item.variacao()),
                    item.descricao(),
                    item.incluidoNoSaldoDaConta(),
                    Conta.de(item.conta()));
        }
    }

    /** A outra conta da transferência. */
    public record Conta(UUID id, String nome, boolean arquivada) {

        static Conta de(DetalheDoInvestimentoDto.Conta conta) {
            return conta == null ? null : new Conta(conta.id(), conta.nome(), conta.arquivada());
        }
    }

    public static DetalheDoInvestimentoResponse de(DetalheDoInvestimentoDto detalhe) {
        return new DetalheDoInvestimentoResponse(
                InvestimentoResponse.de(detalhe.produto()),
                detalhe.historico().stream().map(Item::de).toList());
    }
}
