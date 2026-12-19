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

    List<LancamentoEntity> findByUserIdAndTipoNotAndDataBetweenOrderByDataDescCriadoEmDesc(
            UUID userId, TipoLancamento tipo, LocalDate inicio, LocalDate fim);

    List<LancamentoEntity> findByTransferenciaIdAndUserId(UUID transferenciaId, UUID userId);

    /** Junta com a conta para trazer o nome; o userId filtra as duas tabelas. */
    @Query("""
            select l.transferenciaId as transferenciaId, c.id as contaId, c.nome as nome
            from LancamentoEntity l join ContaEntity c on c.id = l.contaId
            where l.userId = :userId and c.userId = :userId
              and l.transferenciaId in :transferenciaIds and l.contaId <> :contaId
            """)
    List<OutraContaDaLinha> buscarOutrasContas(
            @Param("transferenciaIds") Collection<UUID> transferenciaIds,
            @Param("contaId") UUID contaId,
            @Param("userId") UUID userId);

    boolean existsByContaIdAndUserIdAndTipoNot(UUID contaId, UUID userId, TipoLancamento tipo);

    boolean existsByCategoriaIdAndUserId(UUID categoriaId, UUID userId);

    /** Sem join com conta: lançamento de conta arquivada também entra no total do mês. */
    @Query("""
            select l.categoriaId as categoriaId, l.tipo as tipo, sum(l.valor) as total
            from LancamentoEntity l
            where l.userId = :userId and l.tipo in :tipos and l.data between :inicio and :fim
            group by l.categoriaId, l.tipo
            """)
    List<TotalDaCategoria> somarPorCategoria(
            @Param("userId") UUID userId,
            @Param("tipos") Collection<TipoLancamento> tipos,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    void deleteByContaIdAndUserId(UUID contaId, UUID userId);

    @Query("""
            select l.contaId as contaId, sum(l.valor) as saldo
            from LancamentoEntity l
            where l.userId = :userId and l.contaId in :contaIds
            group by l.contaId
            """)
    List<SaldoDaConta> somarPorConta(@Param("contaIds") Collection<UUID> contaIds, @Param("userId") UUID userId);

    interface OutraContaDaLinha {

        UUID getTransferenciaId();

        UUID getContaId();

        String getNome();
    }

    interface TotalDaCategoria {

        UUID getCategoriaId();

        TipoLancamento getTipo();

        BigDecimal getTotal();
    }

    interface SaldoDaConta {

        UUID getContaId();

        BigDecimal getSaldo();
    }
}
