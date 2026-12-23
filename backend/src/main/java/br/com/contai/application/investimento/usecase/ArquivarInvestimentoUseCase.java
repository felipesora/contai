package br.com.contai.application.investimento.usecase;

import br.com.contai.application.conta.usecase.ArquivarContaUseCase;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Some da lista e do total, mas o histórico continua. */
@Service
@Transactional
public class ArquivarInvestimentoUseCase {

    private final ProdutosDoUsuario produtos;
    private final ArquivarContaUseCase arquivarConta;

    public ArquivarInvestimentoUseCase(ProdutosDoUsuario produtos, ArquivarContaUseCase arquivarConta) {
        this.produtos = produtos;
        this.arquivarConta = arquivarConta;
    }

    public void executar(UUID id) {
        arquivarConta.executar(produtos.travarAtivo(id).getId());
    }
}
