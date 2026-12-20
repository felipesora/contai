package br.com.contai.application.recorrencia.usecase;

import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Parte comum dos casos de uso de recorrência. Recorrência de outro usuário é 404 (ADR 0010). */
@Component
public class RecorrenciasDoUsuario {

    private final RecorrenciaRepository recorrenciaRepository;
    private final CurrentUser currentUser;
    private final Calendario calendario;

    public RecorrenciasDoUsuario(
            RecorrenciaRepository recorrenciaRepository, CurrentUser currentUser, Calendario calendario) {
        this.recorrenciaRepository = recorrenciaRepository;
        this.currentUser = currentUser;
        this.calendario = calendario;
    }

    public Recorrencia buscar(UUID recorrenciaId) {
        return recorrenciaRepository
                .buscarPorId(recorrenciaId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Recorrência não encontrada."));
    }

    /** Como o {@link #buscar}, travando a linha até o fim da transação: ver o RecorrenciaRepository. */
    public Recorrencia buscarTravando(UUID recorrenciaId) {
        return recorrenciaRepository
                .buscarPorIdTravando(recorrenciaId, currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Recorrência não encontrada."));
    }

    public UUID userId() {
        return currentUser.id();
    }

    /** O mês de hoje em São Paulo: o relógio da aplicação é UTC, e no dia 31 às 22h já seria o mês seguinte. */
    public YearMonth mesAtual() {
        return YearMonth.from(calendario.hoje());
    }
}
