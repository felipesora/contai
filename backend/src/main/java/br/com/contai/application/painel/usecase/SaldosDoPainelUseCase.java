package br.com.contai.application.painel.usecase;

import br.com.contai.application.painel.dto.SaldosDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.painel.model.SaldoPrevisto;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saldo atual, total investido e saldo previsto no último dia do mês (ADR 0028). Saldo atual e total investido são
 * sempre os de hoje, qualquer que seja o mês. Oito consultas no mês atual ou futuro, e duas no passado.
 */
@Service
@Transactional(readOnly = true)
public class SaldosDoPainelUseCase {

    static final int MESES_A_FRENTE = 24;

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CompromissosPendentes compromissos;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public SaldosDoPainelUseCase(
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            CompromissosPendentes compromissos,
            CurrentUser currentUser,
            Calendario calendario) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.compromissos = compromissos;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    public SaldosDto executar(YearMonth mes) {
        LocalDate hoje = calendario.hoje();
        YearMonth mesAtual = YearMonth.from(hoje);
        if (mes.isAfter(mesAtual.plusMonths(MESES_A_FRENTE))) {
            throw new RegraDeNegocioException("Escolha um mês até " + MESES_A_FRENTE + " meses à frente.");
        }

        UUID userId = currentUser.id();
        List<Conta> ativas = contaRepository.listarAtivas(userId);
        Map<UUID, BigDecimal> saldos = lancamentoRepository.calcularSaldos(
                ativas.stream().map(Conta::getId).toList(), userId);
        BigDecimal saldoAtual = BigDecimal.ZERO.setScale(2);
        BigDecimal totalInvestido = BigDecimal.ZERO.setScale(2);
        Set<UUID> contasDoSaldo = new HashSet<>();
        for (Conta conta : ativas) {
            BigDecimal saldo = saldos.getOrDefault(conta.getId(), BigDecimal.ZERO);
            if (conta.getTipo() == TipoConta.INVESTIMENTO) {
                totalInvestido = totalInvestido.add(saldo);
            } else {
                saldoAtual = saldoAtual.add(saldo);
                contasDoSaldo.add(conta.getId());
            }
        }

        SaldoPrevisto previsto = null;
        if (!mes.isBefore(mesAtual)) {
            previsto = SaldoPrevisto.calcular(saldoAtual, compromissos.ate(mes.atEndOfMonth(), hoje), contasDoSaldo);
        }
        return new SaldosDto(mes, saldoAtual, totalInvestido, previsto);
    }
}
