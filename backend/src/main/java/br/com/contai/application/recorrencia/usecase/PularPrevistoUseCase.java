package br.com.contai.application.recorrencia.usecase;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Diz que o previsto daquele mês não aconteceu. Vale também para recorrência encerrada, que pode ter atrasados. */
@Service
@Transactional
public class PularPrevistoUseCase {

    private final OcorrenciasDoUsuario ocorrencias;
    private final OcorrenciaRepository ocorrenciaRepository;

    public PularPrevistoUseCase(OcorrenciasDoUsuario ocorrencias, OcorrenciaRepository ocorrenciaRepository) {
        this.ocorrencias = ocorrencias;
        this.ocorrenciaRepository = ocorrenciaRepository;
    }

    public void executar(UUID recorrenciaId, YearMonth mesReferencia) {
        Ocorrencia ocorrencia = ocorrencias.buscarOuCriar(recorrenciaId, mesReferencia);
        ocorrencia.pular();
        ocorrenciaRepository.salvar(ocorrencia);
    }
}
