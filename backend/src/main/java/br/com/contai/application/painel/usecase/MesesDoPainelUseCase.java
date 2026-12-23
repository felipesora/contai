package br.com.contai.application.painel.usecase;

import br.com.contai.application.painel.dto.MesDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.NaturezaDaTransferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.EntradasPorMes;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.TotalPorMes;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Receitas, despesas e investimentos de cada mês do ano, para as barras do mês e as linhas do ano do painel (issue
 * #184). Só o que já aconteceu, nada previsto. Duas consultas, somadas no banco por mês (ADR 0011).
 *
 * <p>Despesas somam DESPESA e PAGAMENTO_FATURA: aqui a compra do cartão conta quando a fatura é paga, e o pagamento é o
 * que saiu da conta. Investimento é a entrada de uma transferência que veio de conta comum para conta de investimento
 * ({@link NaturezaDaTransferencia#INVESTIMENTO}); o resgate não desconta nada.
 */
@Service
@Transactional(readOnly = true)
public class MesesDoPainelUseCase {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final LancamentoRepository lancamentoRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public MesesDoPainelUseCase(
            LancamentoRepository lancamentoRepository, CurrentUser currentUser, Calendario calendario) {
        this.lancamentoRepository = lancamentoRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    /** Sempre 12 meses, de janeiro a dezembro. */
    public List<MesDto> executar(Year ano) {
        YearMonth mesAtual = YearMonth.from(calendario.hoje());
        Map<YearMonth, BigDecimal> receitas = new HashMap<>();
        Map<YearMonth, BigDecimal> despesas = new HashMap<>();
        Map<YearMonth, BigDecimal> investimentos = new HashMap<>();

        YearMonth janeiro = ano.atMonth(Month.JANUARY);
        if (!janeiro.isAfter(mesAtual)) {
            UUID userId = currentUser.id();
            LocalDate inicio = janeiro.atDay(1);
            // O mês atual entra inteiro, como na tela Lançamentos
            YearMonth ultimo = ano.atMonth(Month.DECEMBER);
            LocalDate fim = (ultimo.isAfter(mesAtual) ? mesAtual : ultimo).atEndOfMonth();

            for (TotalPorMes t : lancamentoRepository.somarPorMes(inicio, fim, userId)) {
                switch (t.tipo()) {
                    case RECEITA -> receitas.merge(t.mes(), t.total(), BigDecimal::add);
                    // Despesa vem negativa do banco; o gráfico compara tamanhos, então vai positiva
                    case DESPESA, PAGAMENTO_FATURA ->
                        despesas.merge(t.mes(), t.total().negate(), BigDecimal::add);
                    default -> {}
                }
            }
            for (EntradasPorMes e : lancamentoRepository.somarEntradasDeTransferenciaPorMes(inicio, fim, userId)) {
                if (NaturezaDaTransferencia.entre(e.origem(), e.destino()) == NaturezaDaTransferencia.INVESTIMENTO) {
                    investimentos.merge(e.mes(), e.total(), BigDecimal::add);
                }
            }
        }

        List<MesDto> meses = new ArrayList<>(12);
        for (Month m : Month.values()) {
            YearMonth mes = ano.atMonth(m);
            if (mes.isAfter(mesAtual)) {
                meses.add(new MesDto(mes, null, null, null));
            } else {
                meses.add(new MesDto(
                        mes,
                        receitas.getOrDefault(mes, ZERO),
                        despesas.getOrDefault(mes, ZERO),
                        investimentos.getOrDefault(mes, ZERO)));
            }
        }
        return meses;
    }
}
