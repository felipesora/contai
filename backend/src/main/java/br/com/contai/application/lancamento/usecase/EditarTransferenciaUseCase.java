package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.TransferenciaDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EditarTransferenciaUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;

    public EditarTransferenciaUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador,
            Calendario calendario) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
        this.calendario = calendario;
    }

    /** {@code incluidoNoSaldoDaOrigem} ou {@code incluidoNoSaldoDoDestino} nulo mantém o que está gravado. */
    public TransferenciaDto executar(
            UUID transferenciaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Boolean incluidoNoSaldoDaOrigem,
            Boolean incluidoNoSaldoDoDestino) {
        Transferencia transferencia = lancamentos.buscarTransferencia(transferenciaId);
        Conta origem = contas.buscarAtiva(transferencia.saida().getContaId());
        Conta destino = contas.buscarAtiva(transferencia.entrada().getContaId());
        transferencia.editar(
                valor, data, descricao, incluidoNoSaldoDaOrigem, incluidoNoSaldoDoDestino, calendario.hoje());

        lancamentoRepository.salvar(transferencia.saida());
        lancamentoRepository.salvar(transferencia.entrada());
        recalculador.recalcular(origem);
        recalculador.recalcular(destino);
        return TransferenciaDto.de(transferencia, origem, destino);
    }
}
