package br.com.contai.infra.lancamento.persistence;

import br.com.contai.domain.conta.model.TipoConta;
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

    List<LancamentoEntity> findByContaIdInAndUserId(Collection<UUID> contaIds, UUID userId);

    List<LancamentoEntity> findByContaIdAndUserIdAndDataBetweenOrderByDataAscCriadoEmAsc(
            UUID contaId, UUID userId, LocalDate inicio, LocalDate fim);

    List<LancamentoEntity> findByUserIdAndTipoNotAndDataBetweenOrderByDataDescCriadoEmDesc(
            UUID userId, TipoLancamento tipo, LocalDate inicio, LocalDate fim);

    List<LancamentoEntity> findByTransferenciaIdAndUserId(UUID transferenciaId, UUID userId);

    /** Junta com a conta para trazer o nome, o tipo e se está arquivada; o userId filtra as duas tabelas. */
    @Query("""
            select l.transferenciaId as transferenciaId, c.id as contaId, c.nome as nome, c.tipo as tipo,
                   c.arquivada as arquivada, l.incluidoNoSaldoInicial as incluidoNoSaldoInicial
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

    @Query("""
            select extract(year from l.data) as ano, extract(month from l.data) as mes, l.tipo as tipo,
                   sum(l.valor) as total
            from LancamentoEntity l
            where l.userId = :userId and l.tipo in :tipos and l.data between :inicio and :fim
            group by extract(year from l.data), extract(month from l.data), l.tipo
            """)
    List<TotalDoMes> somarPorMes(
            @Param("userId") UUID userId,
            @Param("tipos") Collection<TipoLancamento> tipos,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim);

    /**
     * A linha de entrada (valor positivo) junta com a de saída da mesma transferência, para saber o tipo da conta de
     * origem. O userId filtra as quatro tabelas.
     */
    @Query("""
            select extract(year from e.data) as ano, extract(month from e.data) as mes,
                   co.tipo as origem, cd.tipo as destino, sum(e.valor) as total
            from LancamentoEntity e
            join ContaEntity cd on cd.id = e.contaId
            join LancamentoEntity s on s.transferenciaId = e.transferenciaId and s.id <> e.id
            join ContaEntity co on co.id = s.contaId
            where e.userId = :userId and cd.userId = :userId and s.userId = :userId and co.userId = :userId
              and e.tipo = br.com.contai.domain.lancamento.model.TipoLancamento.TRANSFERENCIA and e.valor > 0
              and e.data between :inicio and :fim
            group by extract(year from e.data), extract(month from e.data), co.tipo, cd.tipo
            """)
    List<EntradasDoMes> somarEntradasDeTransferenciaPorMes(
            @Param("userId") UUID userId, @Param("inicio") LocalDate inicio, @Param("fim") LocalDate fim);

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

        TipoConta getTipo();

        boolean isArquivada();

        boolean isIncluidoNoSaldoInicial();
    }

    interface TotalDaCategoria {

        UUID getCategoriaId();

        TipoLancamento getTipo();

        BigDecimal getTotal();
    }

    interface TotalDoMes {

        Integer getAno();

        Integer getMes();

        TipoLancamento getTipo();

        BigDecimal getTotal();
    }

    interface EntradasDoMes {

        Integer getAno();

        Integer getMes();

        TipoConta getOrigem();

        TipoConta getDestino();

        BigDecimal getTotal();
    }

    interface SaldoDaConta {

        UUID getContaId();

        BigDecimal getSaldo();
    }
}
