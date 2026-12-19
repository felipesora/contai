package br.com.contai.infra.categoria.persistence;

import br.com.contai.domain.categoria.model.TipoCategoria;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela categoria. Só o CategoriaRepositoryAdapter usa. */
interface CategoriaJpaRepository extends JpaRepository<CategoriaEntity, UUID> {

    Optional<CategoriaEntity> findByIdAndUserId(UUID id, UUID userId);

    // lower(), e não o IgnoreCase do Spring Data (que usa upper), para comparar como o índice único da V4
    @Query("""
            SELECT c FROM CategoriaEntity c
            WHERE c.userId = :userId AND c.tipo = :tipo AND lower(c.nome) = lower(:nome)
            """)
    Optional<CategoriaEntity> buscarPorNome(
            @Param("userId") UUID userId, @Param("tipo") TipoCategoria tipo, @Param("nome") String nome);

    List<CategoriaEntity> findByIdInAndUserId(Collection<UUID> ids, UUID userId);

    List<CategoriaEntity> findByUserIdAndArquivadaFalseOrderByTipoAscNomeAsc(UUID userId);

    List<CategoriaEntity> findByUserIdAndArquivadaTrueOrderByTipoAscNomeAsc(UUID userId);
}
