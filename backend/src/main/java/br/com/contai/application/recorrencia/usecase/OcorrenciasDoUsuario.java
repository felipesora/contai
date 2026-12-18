package br.com.contai.application.recorrencia.usecase;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Parte comum dos casos de uso que mexem no previsto de um mês. Recorrência de outro usuário é 404 (ADR 0010), e
 * também o mês de referência que não existe nela: antes do início, depois do fim ou outro mês na anual.
 */
@Component
public class OcorrenciasDoUsuario {

    private final RecorrenciasDoUsuario recorrencias;
    private final OcorrenciaRepository ocorrenciaRepository;
    private final Clock clock;

    public OcorrenciasDoUsuario(
            RecorrenciasDoUsuario recorrencias, OcorrenciaRepository ocorrenciaRepository, Clock clock) {
        this.recorrencias = recorrencias;
        this.ocorrenciaRepository = ocorrenciaRepository;
        this.clock = clock;
    }

    /** A linha que já existe, ou vazio se nada aconteceu ainda com esse mês. */
    public Optional<Ocorrencia> buscarGravada(UUID recorrenciaId, YearMonth mesReferencia) {
        Recorrencia recorrencia = recorrenciaComOMes(recorrenciaId, mesReferencia);
        return ocorrenciaRepository.buscar(recorrencia.getId(), mesReferencia, recorrencia.getUserId());
    }

    /** A linha que já existe, ou uma nova, ainda não gravada. */
    public Ocorrencia buscarOuCriar(UUID recorrenciaId, YearMonth mesReferencia) {
        Recorrencia recorrencia = recorrenciaComOMes(recorrenciaId, mesReferencia);
        return ocorrenciaRepository
                .buscar(recorrencia.getId(), mesReferencia, recorrencia.getUserId())
                .orElseGet(() -> Ocorrencia.nova(recorrencia.getUserId(), recorrencia.getId(), mesReferencia, clock));
    }

    private Recorrencia recorrenciaComOMes(UUID recorrenciaId, YearMonth mesReferencia) {
        Recorrencia recorrencia = recorrencias.buscar(recorrenciaId);
        if (!recorrencia.temMesDeReferencia(mesReferencia)) {
            throw new RecursoNaoEncontradoException("Esta recorrência não tem ocorrência em " + mesReferencia + ".");
        }
        return recorrencia;
    }
}
