package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Receita ou despesa. Transferência tem caso de uso próprio, e o SALDO_INICIAL só o sistema cria. */
@Service
@Transactional
public class CriarLancamentoUseCase {

    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;
    private final Clock clock;

    public CriarLancamentoUseCase(
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador,
            Calendario calendario,
            Clock clock) {
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
        this.calendario = calendario;
        this.clock = clock;
    }

    public LancamentoDto executar(
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoInicial) {
        Conta conta = contas.buscarAtiva(contaId);
        Lancamento lancamento = Lancamento.criar(
                conta.getUserId(),
                conta.getId(),
                tipo,
                valor,
                data,
                descricao,
                incluidoNoSaldoInicial,
                calendario.hoje(),
                clock);

        lancamentoRepository.salvar(lancamento);
        recalculador.recalcular(conta);
        return LancamentoDto.de(lancamento);
    }
}
