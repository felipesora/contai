package br.com.contai.application.recorrencia.usecase;

import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O previsto volta a esperar confirmação, com a data ajustada se tinha. Sem pulo, não muda nada. */
@Service
@Transactional
public class DesfazerPuloUseCase {

    private final OcorrenciasDoUsuario ocorrencias;
    private final OcorrenciaRepository ocorrenciaRepository;

    public DesfazerPuloUseCase(OcorrenciasDoUsuario ocorrencias, OcorrenciaRepository ocorrenciaRepository) {
        this.ocorrencias = ocorrencias;
        this.ocorrenciaRepository = ocorrenciaRepository;
    }

    public void executar(UUID recorrenciaId, YearMonth mesReferencia) {
        ocorrencias.buscarGravada(recorrenciaId, mesReferencia).ifPresent(ocorrencia -> {
            ocorrencia.desfazerPulo();
            ocorrenciaRepository.salvar(ocorrencia);
        });
    }
}
