package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ExcluirTransferenciaUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;

    public ExcluirTransferenciaUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
    }

    public void executar(UUID transferenciaId) {
        Transferencia transferencia = lancamentos.buscarTransferencia(transferenciaId);
        Conta origem = contas.buscarAtiva(transferencia.saida().getContaId());
        Conta destino = contas.buscarAtiva(transferencia.entrada().getContaId());

        lancamentoRepository.excluir(transferencia.saida());
        lancamentoRepository.excluir(transferencia.entrada());
        recalculador.recalcular(origem);
        recalculador.recalcular(destino);
    }
}
