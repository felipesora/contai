package br.com.contai.application.recorrencia.usecase;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A data só daquele mês. Editar a recorrência depois não apaga o ajuste. */
@Service
@Transactional
public class AjustarDataPrevistoUseCase {

    private final OcorrenciasDoUsuario ocorrencias;
    private final OcorrenciaRepository ocorrenciaRepository;

    public AjustarDataPrevistoUseCase(OcorrenciasDoUsuario ocorrencias, OcorrenciaRepository ocorrenciaRepository) {
        this.ocorrencias = ocorrencias;
        this.ocorrenciaRepository = ocorrenciaRepository;
    }

    /** {@code data} nula volta para a regra. */
    public void executar(UUID recorrenciaId, YearMonth mesReferencia, LocalDate data) {
        if (data == null) {
            // Sem linha, o mês já está na regra: não há o que gravar
            ocorrencias.buscarGravada(recorrenciaId, mesReferencia).ifPresent(this::voltarParaARegra);
            return;
        }
        Ocorrencia ocorrencia = ocorrencias.buscarOuCriar(recorrenciaId, mesReferencia);
        ocorrencia.ajustarData(data);
        ocorrenciaRepository.salvar(ocorrencia);
    }

    private void voltarParaARegra(Ocorrencia ocorrencia) {
        ocorrencia.ajustarData(null);
        ocorrenciaRepository.salvar(ocorrencia);
    }
}
