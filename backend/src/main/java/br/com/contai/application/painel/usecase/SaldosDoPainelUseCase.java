package br.com.contai.application.painel.usecase;

import br.com.contai.application.investimento.usecase.CalculadoraDeInvestimentos;
import br.com.contai.application.painel.dto.SaldosDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.NumerosDoInvestimento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.painel.model.SaldoPrevisto;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Saldo atual, total investido e saldo previsto no último dia do mês (ADR 0028). Saldo atual e total investido são
 * sempre os de hoje, qualquer que seja o mês. O total investido é o mesmo da tela Investimentos: a soma do valor atual,
 * e não a dos lançamentos (ADR 0030). Dez consultas no mês atual ou futuro, e quatro no passado, para qualquer número de
 * contas e produtos.
 */
@Service
@Transactional(readOnly = true)
public class SaldosDoPainelUseCase {

    static final int MESES_A_FRENTE = 24;

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CalculadoraDeInvestimentos investimentos;
    private final CompromissosPendentes compromissos;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public SaldosDoPainelUseCase(
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            CalculadoraDeInvestimentos investimentos,
            CompromissosPendentes compromissos,
            CurrentUser currentUser,
            Calendario calendario) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.investimentos = investimentos;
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
        Map<Boolean, List<Conta>> ativas = contaRepository.listarAtivas(userId).stream()
                .collect(Collectors.partitioningBy(conta -> conta.getTipo() == TipoConta.INVESTIMENTO));
        List<Conta> produtos = ativas.get(true);
        Set<UUID> contasDoSaldo = ativas.get(false).stream().map(Conta::getId).collect(Collectors.toSet());

        BigDecimal saldoAtual = lancamentoRepository.calcularSaldos(contasDoSaldo, userId).values().stream()
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        NumerosDoInvestimento investido =
                NumerosDoInvestimento.somar(investimentos.calcular(produtos, userId).values().stream()
                        .map(CalculoDoProduto::numeros)
                        .toList());

        SaldoPrevisto previsto = null;
        if (!mes.isBefore(mesAtual)) {
            previsto = SaldoPrevisto.calcular(saldoAtual, compromissos.ate(mes.atEndOfMonth(), hoje), contasDoSaldo);
        }
        return new SaldosDto(
                mes, saldoAtual, investido.valorAtual(), investido.rendimento(), !produtos.isEmpty(), previsto);
    }
}
