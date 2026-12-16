package br.com.contai.infra.lancamento.persistence;

import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Spring Data da tabela lancamento. Só o LancamentoRepositoryAdapter usa. */
interface LancamentoJpaRepository extends JpaRepository<LancamentoEntity, UUID> {

    Optional<LancamentoEntity> findByIdAndUserId(UUID id, UUID userId);

    List<LancamentoEntity> findByContaIdAndUserId(UUID contaId, UUID userId);

    List<LancamentoEntity> findByContaIdAndUserIdAndDataBetweenOrderByDataAscCriadoEmAsc(
            UUID contaId, UUID userId, LocalDate inicio, LocalDate fim);

    List<LancamentoEntity> findByTransferenciaIdAndUserId(UUID transferenciaId, UUID userId);

    List<LancamentoEntity> findByTransferenciaIdInAndUserId(Collection<UUID> transferenciaIds, UUID userId);

    boolean existsByContaIdAndUserIdAndTipoNot(UUID contaId, UUID userId, TipoLancamento tipo);

    void deleteByContaIdAndUserId(UUID contaId, UUID userId);

    @Query("""
            select l.contaId as contaId, sum(l.valor) as saldo
            from LancamentoEntity l
            where l.userId = :userId and l.contaId in :contaIds
            group by l.contaId
            """)
    List<SaldoDaConta> somarPorConta(@Param("contaIds") Collection<UUID> contaIds, @Param("userId") UUID userId);

    interface SaldoDaConta {

        UUID getContaId();

        BigDecimal getSaldo();
    }
}
