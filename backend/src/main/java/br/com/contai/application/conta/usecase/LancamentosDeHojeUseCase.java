package br.com.contai.application.conta.usecase;

import br.com.contai.application.conta.dto.LancamentosDeHojeDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * O aviso da tela de corrigir o saldo, com a mesma regra da correção ({@link Lancamento#entraNaCorrecaoDeHoje}): o
 * lançamento de hoje que uma correção anterior já incluiu não conta de novo.
 */
@Service
@Transactional(readOnly = true)
public class LancamentosDeHojeUseCase {

    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;
    private final Calendario calendario;

    public LancamentosDeHojeUseCase(
            ContasDoUsuario contas, LancamentoRepository lancamentoRepository, Calendario calendario) {
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
        this.calendario = calendario;
    }

    public LancamentosDeHojeDto executar(UUID contaId) {
        Conta conta = contas.buscar(contaId);
        LocalDate hoje = calendario.hoje();
        List<Lancamento> deHoje = lancamentoRepository.listarPorConta(conta.getId(), conta.getUserId()).stream()
                .filter(lancamento -> lancamento.entraNaCorrecaoDeHoje(hoje))
                .toList();
        BigDecimal total = deHoje.stream().map(Lancamento::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new LancamentosDeHojeDto(deHoje.size(), total);
    }
}
