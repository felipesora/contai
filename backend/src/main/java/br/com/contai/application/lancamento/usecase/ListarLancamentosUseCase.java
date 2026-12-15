package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Extrato de uma conta no mês. Conta arquivada também lista: o histórico continua. */
@Service
@Transactional(readOnly = true)
public class ListarLancamentosUseCase {

    private final ContasDoUsuario contas;
    private final LancamentoRepository lancamentoRepository;

    public ListarLancamentosUseCase(ContasDoUsuario contas, LancamentoRepository lancamentoRepository) {
        this.contas = contas;
        this.lancamentoRepository = lancamentoRepository;
    }

    public List<LancamentoDto> executar(UUID contaId, YearMonth mes) {
        Conta conta = contas.buscar(contaId);
        return lancamentoRepository
                .listarPorContaEPeriodo(conta.getId(), mes.atDay(1), mes.atEndOfMonth(), conta.getUserId())
                .stream()
                .map(LancamentoDto::de)
                .toList();
    }
}
