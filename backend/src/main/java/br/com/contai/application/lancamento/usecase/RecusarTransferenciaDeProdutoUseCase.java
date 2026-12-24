package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Em {@code /api/transferencias}, só contas comuns: aplicação e resgate têm regras do produto, que ficam em
 * {@code /api/investimentos} (ADR 0030). A recusa não pode ficar nos casos de uso de transferência porque o módulo
 * {@code investimento} aplica e resgata por eles.
 */
@Service
@Transactional(readOnly = true)
public class RecusarTransferenciaDeProdutoUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;

    public RecusarTransferenciaDeProdutoUseCase(LancamentosDoUsuario lancamentos, ContasDoUsuario contas) {
        this.lancamentos = lancamentos;
        this.contas = contas;
    }

    public void executar(UUID contaOrigemId, UUID contaDestinoId) {
        // Busca as duas antes de olhar o tipo: com uma conta de outro usuário, a resposta é 404, e não 422
        Conta origem = contas.buscar(contaOrigemId);
        Conta destino = contas.buscar(contaDestinoId);
        if (origem.getTipo() == TipoConta.INVESTIMENTO || destino.getTipo() == TipoConta.INVESTIMENTO) {
            throw new RegraDeNegocioException("Para aplicar, resgatar ou mudar uma dessas, use a tela Investimentos.");
        }
    }

    public void executar(UUID transferenciaId) {
        Transferencia transferencia = lancamentos.buscarTransferencia(transferenciaId);
        executar(transferencia.saida().getContaId(), transferencia.entrada().getContaId());
    }
}
