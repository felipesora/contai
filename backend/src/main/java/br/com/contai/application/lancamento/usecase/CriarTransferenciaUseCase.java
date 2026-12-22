package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.TransferenciaDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** As duas linhas são gravadas na mesma transação: se a segunda falhar, a primeira é desfeita (ADR 0022). */
@Service
@Transactional
public class CriarTransferenciaUseCase {

    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;
    private final Clock clock;

    public CriarTransferenciaUseCase(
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

    public TransferenciaDto executar(
            UUID contaOrigemId,
            UUID contaDestinoId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoDaOrigem,
            boolean incluidoNoSaldoDoDestino) {
        Conta origem = contas.buscarAtiva(contaOrigemId);
        Conta destino = contas.buscarAtiva(contaDestinoId);
        Transferencia transferencia = Transferencia.criar(
                origem.getUserId(),
                origem.getId(),
                destino.getId(),
                valor,
                data,
                descricao,
                incluidoNoSaldoDaOrigem,
                incluidoNoSaldoDoDestino,
                calendario.hoje(),
                clock);

        lancamentoRepository.salvar(transferencia.saida());
        lancamentoRepository.salvar(transferencia.entrada());
        recalculador.recalcular(origem);
        recalculador.recalcular(destino);
        return TransferenciaDto.de(transferencia, origem, destino);
    }
}
