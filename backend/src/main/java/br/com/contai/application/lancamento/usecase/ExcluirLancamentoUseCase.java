package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Excluir um pagamento de fatura reabre a fatura sem código nenhum aqui: a chave estrangeira anula a ligação
 * (ADR 0027).
 */
@Service
@Transactional
public class ExcluirLancamentoUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;

    public ExcluirLancamentoUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
    }

    public void executar(UUID lancamentoId) {
        Lancamento lancamento = lancamentos.buscar(lancamentoId);
        if (lancamento.getTipo() == TipoLancamento.SALDO_INICIAL) {
            throw new RegraDeNegocioException("O saldo inicial não é excluído: corrija o saldo de hoje da conta.");
        }
        if (lancamento.getTipo() == TipoLancamento.TRANSFERENCIA) {
            throw new RegraDeNegocioException(
                    "Uma linha de transferência não é excluída sozinha: exclua a transferência.");
        }
        Conta conta = contas.buscarAtiva(lancamento.getContaId());

        lancamentoRepository.excluir(lancamento);
        recalculador.recalcular(conta);
    }
}
