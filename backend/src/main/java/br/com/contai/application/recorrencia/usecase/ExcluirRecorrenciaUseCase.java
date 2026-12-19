package br.com.contai.application.recorrencia.usecase;

import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Só sem nada confirmado: com confirmados, excluir apagaria a origem do histórico, e o caminho é encerrar. */
@Service
@Transactional
public class ExcluirRecorrenciaUseCase {

    private final RecorrenciasDoUsuario recorrencias;
    private final RecorrenciaRepository recorrenciaRepository;
    private final OcorrenciaRepository ocorrenciaRepository;

    public ExcluirRecorrenciaUseCase(
            RecorrenciasDoUsuario recorrencias,
            RecorrenciaRepository recorrenciaRepository,
            OcorrenciaRepository ocorrenciaRepository) {
        this.recorrencias = recorrencias;
        this.recorrenciaRepository = recorrenciaRepository;
        this.ocorrenciaRepository = ocorrenciaRepository;
    }

    public void executar(UUID recorrenciaId) {
        // Travada: uma confirmação ao mesmo tempo não escapa da conferência abaixo
        Recorrencia recorrencia = recorrencias.buscarTravando(recorrenciaId);
        if (ocorrenciaRepository
                .ultimoMesConfirmado(recorrencia.getId(), recorrencia.getUserId())
                .isPresent()) {
            throw new RegraDeNegocioException(
                    "Esta recorrência já tem meses confirmados e não pode ser excluída. Encerre-a para parar os"
                            + " próximos previstos.");
        }
        recorrenciaRepository.excluir(recorrencia);
    }
}
