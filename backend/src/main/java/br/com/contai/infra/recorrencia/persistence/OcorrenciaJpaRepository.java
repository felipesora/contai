package br.com.contai.infra.recorrencia.persistence;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela recorrencia_ocorrencia. Só o OcorrenciaRepositoryAdapter usa. */
interface OcorrenciaJpaRepository extends JpaRepository<OcorrenciaEntity, UUID> {

    Optional<OcorrenciaEntity> findByRecorrenciaIdAndMesReferenciaAndUserId(
            UUID recorrenciaId, LocalDate mesReferencia, UUID userId);

    List<OcorrenciaEntity> findByUserId(UUID userId);

    @Query("""
            SELECT MAX(o.mesReferencia) FROM OcorrenciaEntity o
            WHERE o.recorrenciaId = :recorrenciaId AND o.userId = :userId
              AND (o.lancamentoId IS NOT NULL OR o.compraId IS NOT NULL)
            """)
    Optional<LocalDate> ultimoMesConfirmado(@Param("recorrenciaId") UUID recorrenciaId, @Param("userId") UUID userId);
}
