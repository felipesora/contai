package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EditarLancamentoUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;

    public EditarLancamentoUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
    }

    public LancamentoDto executar(
            UUID lancamentoId, BigDecimal valor, LocalDate data, String descricao, boolean incluidoNoSaldoInicial) {
        Lancamento lancamento = lancamentos.buscar(lancamentoId);
        Conta conta = contas.buscarAtiva(lancamento.getContaId());
        lancamento.editar(valor, data, descricao, incluidoNoSaldoInicial);

        lancamentoRepository.salvar(lancamento);
        recalculador.recalcular(conta);
        return LancamentoDto.de(lancamento);
    }
}
