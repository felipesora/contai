package br.com.contai.application.lancamento.dto;

import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.conta.model.TipoConta;
import java.util.UUID;

/**
 * O produto envolvido numa transferência, para a tela dar o nome certo e abrir o diálogo do produto. Os dois são nulos
 * entre contas comuns.
 */
public record ProdutoDaTransferenciaDto(NaturezaDaTransferencia natureza, UUID produtoId) {

    /** Entre dois produtos, que só existe em dado antigo, não há natureza, e o produto é o de destino. */
    public static ProdutoDaTransferenciaDto entre(UUID origemId, TipoConta origem, UUID destinoId, TipoConta destino) {
        UUID produtoId =
                destino == TipoConta.INVESTIMENTO ? destinoId : origem == TipoConta.INVESTIMENTO ? origemId : null;
        return new ProdutoDaTransferenciaDto(NaturezaDaTransferencia.entre(origem, destino), produtoId);
    }
}
