package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.usecase.MovimentacoesDoProduto.Envolvido;
import br.com.contai.application.investimento.usecase.MovimentacoesDoProduto.Movimentacao;
import br.com.contai.application.lancamento.usecase.ExcluirTransferenciaUseCase;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Exclui uma aplicação ou um resgate. O valor informado por um resgate total fica. */
@Service
@Transactional
public class ExcluirMovimentacaoUseCase {

    private final MovimentacoesDoProduto movimentacoes;
    private final ExcluirTransferenciaUseCase excluirTransferencia;
    private final ConferenciaDoValor conferencia;

    public ExcluirMovimentacaoUseCase(
            MovimentacoesDoProduto movimentacoes,
            ExcluirTransferenciaUseCase excluirTransferencia,
            ConferenciaDoValor conferencia) {
        this.movimentacoes = movimentacoes;
        this.excluirTransferencia = excluirTransferencia;
        this.conferencia = conferencia;
    }

    public void executar(UUID produtoId, UUID transferenciaId) {
        Movimentacao movimentacao = movimentacoes.travar(produtoId, transferenciaId);
        excluirTransferencia.executar(transferenciaId);
        for (Envolvido envolvido : movimentacao.envolvidos()) {
            conferencia.conferir(envolvido.produto(), envolvido.antes());
        }
    }
}
