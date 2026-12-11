package br.com.contai.infra.usuario.persistence;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela token_renovacao. Só o TokenRenovacaoRepositoryAdapter usa. */
interface TokenRenovacaoJpaRepository extends JpaRepository<TokenRenovacaoEntity, UUID> {

    Optional<TokenRenovacaoEntity> findByHashToken(String hashToken);

    /** SELECT ... FOR UPDATE: a linha fica travada até o fim da transação de quem chamou. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TokenRenovacaoEntity t where t.hashToken = :hashToken")
    Optional<TokenRenovacaoEntity> buscarPorHashTravando(@Param("hashToken") String hashToken);

    // flush antes: o UPDATE vê o que ainda estava só em memória; clear depois: o cache não fica desatualizado
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            "update TokenRenovacaoEntity t set t.revogadoEm = :em where t.familiaId = :familiaId and t.revogadoEm is null")
    int revogarFamilia(@Param("familiaId") UUID familiaId, @Param("em") Instant em);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update TokenRenovacaoEntity t set t.revogadoEm = :em where t.userId = :userId and t.revogadoEm is null")
    int revogarTodosDoUsuario(@Param("userId") UUID userId, @Param("em") Instant em);
}
