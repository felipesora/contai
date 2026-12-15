package br.com.contai.application.conta.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Só exclui conta que não tem lançamentos além do saldo inicial; com histórico, ela é arquivada. */
@Service
@Transactional
public class ExcluirContaUseCase {

    private final ContasDoUsuario contas;
    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;

    public ExcluirContaUseCase(
            ContasDoUsuario contas, ContaRepository contaRepository, LancamentoRepository lancamentoRepository) {
        this.contas = contas;
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
    }

    public void executar(UUID contaId) {
        Conta conta = contas.buscar(contaId);
        if (lancamentoRepository.existeAlemDoSaldoInicial(conta.getId(), conta.getUserId())) {
            throw new RegraDeNegocioException("A conta tem lançamentos e não pode ser excluída: arquive a conta.");
        }
        lancamentoRepository.excluirPorConta(conta.getId(), conta.getUserId());
        contaRepository.excluir(conta);
    }
}
