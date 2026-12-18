package br.com.contai.infra.recorrencia.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data da tabela recorrencia_ocorrencia. Só o OcorrenciaRepositoryAdapter usa. */
interface OcorrenciaJpaRepository extends JpaRepository<OcorrenciaEntity, UUID> {

    Optional<OcorrenciaEntity> findByRecorrenciaIdAndMesReferenciaAndUserId(
            UUID recorrenciaId, LocalDate mesReferencia, UUID userId);

    List<OcorrenciaEntity> findByUserId(UUID userId);
}
