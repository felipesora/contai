package br.com.contai.application.conta.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Mantém o SALDO_INICIAL coerente com o saldo informado (ADR 0022). Todo caso de uso que grava ou apaga
 * lançamento chama no fim, na mesma transação. Recalcula sempre, sem testar se o lançamento estava incluído:
 * assim também cobre uma data que muda de um lado para o outro da data de referência.
 */
@Component
public class RecalculadorSaldoInicial {

    private final LancamentoRepository lancamentoRepository;

    public RecalculadorSaldoInicial(LancamentoRepository lancamentoRepository) {
        this.lancamentoRepository = lancamentoRepository;
    }

    public void recalcular(Conta conta) {
        List<Lancamento> lancamentos = lancamentoRepository.listarPorConta(conta.getId(), conta.getUserId());
        Lancamento saldoInicial = lancamentos.stream()
                .filter(l -> l.getTipo() == TipoLancamento.SALDO_INICIAL)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("A conta " + conta.getId() + " não tem SALDO_INICIAL."));

        saldoInicial.recalcularSaldoInicial(
                conta.calcularSaldoInicial(lancamentos), conta.dataDoSaldoInicial(lancamentos));
        lancamentoRepository.salvar(saldoInicial);
    }
}
