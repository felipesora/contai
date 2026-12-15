package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.Transferencia;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Busca de lançamentos do usuário logado. Lançamento de outro usuário é 404 (ADR 0010). */
@Component
class LancamentosDoUsuario {

    private final LancamentoRepository lancamentoRepository;
    private final CurrentUser currentUser;

    LancamentosDoUsuario(LancamentoRepository lancamentoRepository, CurrentUser currentUser) {
        this.lancamentoRepository = lancamentoRepository;
        this.currentUser = currentUser;
    }

    Lancamento buscar(UUID lancamentoId) {
        return lancamentoRepository
                .buscarPorId(lancamentoId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Lançamento não encontrado."));
    }

    Transferencia buscarTransferencia(UUID transferenciaId) {
        List<Lancamento> linhas = lancamentoRepository.listarPorTransferencia(transferenciaId, currentUser.id());
        if (linhas.isEmpty()) {
            throw new RecursoNaoEncontradoException("Transferência não encontrada.");
        }
        return Transferencia.deLinhas(linhas);
    }
}
