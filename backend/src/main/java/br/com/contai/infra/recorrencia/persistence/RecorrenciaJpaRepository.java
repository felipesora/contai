package br.com.contai.infra.recorrencia.persistence;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela recorrencia. Só o RecorrenciaRepositoryAdapter usa. */
interface RecorrenciaJpaRepository extends JpaRepository<RecorrenciaEntity, UUID> {

    Optional<RecorrenciaEntity> findByIdAndUserId(UUID id, UUID userId);

    /** SELECT ... FOR UPDATE: a linha fica travada até o fim da transação de quem chamou. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RecorrenciaEntity r WHERE r.id = :id AND r.userId = :userId")
    Optional<RecorrenciaEntity> buscarPorIdTravando(@Param("id") UUID id, @Param("userId") UUID userId);

    /** {@code inicioDoMes} é o dia 1 do mês atual: o fim também é gravado no dia 1. */
    @Query("""
            SELECT r FROM RecorrenciaEntity r
            WHERE r.userId = :userId AND (r.fim IS NULL OR r.fim >= :inicioDoMes)
            ORDER BY r.nome
            """)
    List<RecorrenciaEntity> listarNaoEncerradas(
            @Param("userId") UUID userId, @Param("inicioDoMes") LocalDate inicioDoMes);

    @Query("""
            SELECT r FROM RecorrenciaEntity r
            WHERE r.userId = :userId AND r.fim < :inicioDoMes
            ORDER BY r.nome
            """)
    List<RecorrenciaEntity> listarEncerradas(@Param("userId") UUID userId, @Param("inicioDoMes") LocalDate inicioDoMes);

    List<RecorrenciaEntity> findByUserId(UUID userId);

    boolean existsByContaIdAndUserId(UUID contaId, UUID userId);

    /** Em SQL porque a RecorrenciaEntity só ganha o cartão na issue #178. */
    @Query(
            value = "SELECT EXISTS (SELECT 1 FROM recorrencia WHERE cartao_id = :cartaoId AND user_id = :userId)",
            nativeQuery = true)
    boolean existePorCartao(@Param("cartaoId") UUID cartaoId, @Param("userId") UUID userId);

    boolean existsByCategoriaIdAndUserId(UUID categoriaId, UUID userId);
}
