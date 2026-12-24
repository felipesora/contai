package br.com.contai.application.investimento.usecase;

import br.com.contai.application.conta.usecase.DesarquivarContaUseCase;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A única escrita que um produto arquivado aceita. */
@Service
@Transactional
public class DesarquivarInvestimentoUseCase {

    private final ProdutosDoUsuario produtos;
    private final DesarquivarContaUseCase desarquivarConta;

    public DesarquivarInvestimentoUseCase(ProdutosDoUsuario produtos, DesarquivarContaUseCase desarquivarConta) {
        this.produtos = produtos;
        this.desarquivarConta = desarquivarConta;
    }

    public void executar(UUID id) {
        if (!produtos.travar(id).isArquivada()) {
            throw new RegraDeNegocioException("Este produto já está ativo.");
        }
        desarquivarConta.executar(id);
    }
}
