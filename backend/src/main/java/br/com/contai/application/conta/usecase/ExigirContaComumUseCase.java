package br.com.contai.application.conta.usecase;

import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Para {@code /api/contas}, um produto de investimento não existe (ADR 0030). A conferência fica fora de arquivar,
 * desarquivar e excluir porque o módulo {@code investimento} usa esses casos de uso nos produtos.
 */
@Service
@Transactional(readOnly = true)
public class ExigirContaComumUseCase {

    private final ContasDoUsuario contas;

    public ExigirContaComumUseCase(ContasDoUsuario contas) {
        this.contas = contas;
    }

    public void executar(UUID contaId) {
        if (contas.buscar(contaId).getTipo() == TipoConta.INVESTIMENTO) {
            throw new RecursoNaoEncontradoException("Conta não encontrada.");
        }
    }
}
