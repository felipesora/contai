package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.TransferenciaDto;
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

    public EditarTransferenciaUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
    }

    public TransferenciaDto executar(UUID transferenciaId, BigDecimal valor, LocalDate data, String descricao) {
        Transferencia transferencia = lancamentos.buscarTransferencia(transferenciaId);
        Conta origem = contas.buscarAtiva(transferencia.saida().getContaId());
        Conta destino = contas.buscarAtiva(transferencia.entrada().getContaId());
        transferencia.editar(valor, data, descricao);

        lancamentoRepository.salvar(transferencia.saida());
        lancamentoRepository.salvar(transferencia.entrada());
        recalculador.recalcular(origem);
        recalculador.recalcular(destino);
        return TransferenciaDto.de(transferencia);
    }
}
