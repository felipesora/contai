package br.com.contai.infra.recorrencia.persistence;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.repository.OcorrenciaRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class OcorrenciaRepositoryAdapter implements OcorrenciaRepository {

    private final OcorrenciaJpaRepository jpa;

    OcorrenciaRepositoryAdapter(OcorrenciaJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Ocorrencia> buscar(UUID recorrenciaId, YearMonth mesReferencia, UUID userId) {
        return jpa.findByRecorrenciaIdAndMesReferenciaAndUserId(recorrenciaId, mesReferencia.atDay(1), userId)
                .map(OcorrenciaEntity::paraDominio);
    }

    @Override
    public List<Ocorrencia> listarPorUsuario(UUID userId) {
        return jpa.findByUserId(userId).stream()
                .map(OcorrenciaEntity::paraDominio)
                .toList();
    }

    @Override
    public Optional<YearMonth> ultimoMesConfirmado(UUID recorrenciaId, UUID userId) {
        return jpa.ultimoMesConfirmado(recorrenciaId, userId).map(YearMonth::from);
    }

    @Override
    public void salvar(Ocorrencia ocorrencia) {
        jpa.save(OcorrenciaEntity.de(ocorrencia));
    }
}
