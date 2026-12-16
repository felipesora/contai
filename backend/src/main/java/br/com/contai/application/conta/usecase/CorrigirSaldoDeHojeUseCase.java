package br.com.contai.application.conta.usecase;

import br.com.contai.application.conta.dto.ContaDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Grava o novo saldo de hoje, move a data de referência para hoje e recalcula o SALDO_INICIAL (ADR 0022). */
@Service
@Transactional
public class CorrigirSaldoDeHojeUseCase {

    private final ContasDoUsuario contas;
    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;

    public CorrigirSaldoDeHojeUseCase(
            ContasDoUsuario contas,
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador,
            Calendario calendario) {
        this.contas = contas;
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
        this.calendario = calendario;
    }

    public ContaDto executar(UUID contaId, BigDecimal saldoDeHoje) {
        Conta conta = contas.buscar(contaId);
        LocalDate hoje = calendario.hoje();
        conta.corrigirSaldoDeHoje(saldoDeHoje, hoje);
        contaRepository.salvar(conta);
        incluirLancamentosDeHojeNoSaldoInformado(conta, hoje);
        recalculador.recalcular(conta);
        return ContaDto.de(conta, contas.saldo(conta));
    }

    /**
     * Quem informa o saldo de hoje informa um valor que já tem os lançamentos de hoje registrados até agora.
     * Sem isso, um lançamento de hoje com resposta "não" seria somado de novo por cima do valor informado.
     */
    private void incluirLancamentosDeHojeNoSaldoInformado(Conta conta, LocalDate hoje) {
        for (Lancamento lancamento : lancamentoRepository.listarPorConta(conta.getId(), conta.getUserId())) {
            if (lancamento.getTipo() != TipoLancamento.SALDO_INICIAL
                    && lancamento.getData().isEqual(hoje)
                    && !lancamento.isIncluidoNoSaldoInicial()) {
                lancamento.marcarComoIncluidoNoSaldoInicial();
                lancamentoRepository.salvar(lancamento);
            }
        }
    }
}
