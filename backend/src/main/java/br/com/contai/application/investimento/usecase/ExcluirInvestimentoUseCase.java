package br.com.contai.application.investimento.usecase;

import br.com.contai.application.conta.usecase.ExcluirContaUseCase;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Só sem movimentações. Os valores informados são apagados junto, pela chave estrangeira (V8). */
@Service
@Transactional
public class ExcluirInvestimentoUseCase {

    private final ProdutosDoUsuario produtos;
    private final LancamentoRepository lancamentoRepository;
    private final ExcluirContaUseCase excluirConta;

    public ExcluirInvestimentoUseCase(
            ProdutosDoUsuario produtos, LancamentoRepository lancamentoRepository, ExcluirContaUseCase excluirConta) {
        this.produtos = produtos;
        this.lancamentoRepository = lancamentoRepository;
        this.excluirConta = excluirConta;
    }

    public void executar(UUID id) {
        Conta produto = produtos.travarAtivo(id);
        if (lancamentoRepository.existeAlemDoSaldoInicial(id, produto.getUserId())) {
            throw new RegraDeNegocioException(
                    "Este produto tem movimentações e não pode ser excluído. Arquive: o histórico continua.");
        }
        excluirConta.executar(id);
    }
}
