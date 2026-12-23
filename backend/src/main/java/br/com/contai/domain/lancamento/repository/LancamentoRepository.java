package br.com.contai.domain.lancamento.repository;

import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Toda busca recebe o userId: lançamento de outro usuário volta vazio (ADR 0010). */
public interface LancamentoRepository {

    Optional<Lancamento> buscarPorId(UUID id, UUID userId);

    /** Inclui o SALDO_INICIAL; é a lista que Conta.calcularSaldoInicial recebe. */
    List<Lancamento> listarPorConta(UUID contaId, UUID userId);

    /** Como o {@link #listarPorConta}, de várias contas numa consulta só. */
    List<Lancamento> listarPorContas(Collection<UUID> contaIds, UUID userId);

    /** Extrato: lançamentos entre as duas datas, inclusive, por data e depois por ordem de criação. */
    List<Lancamento> listarPorContaEPeriodo(UUID contaId, LocalDate inicio, LocalDate fim, UUID userId);

    /**
     * Lançamentos de todas as contas do usuário entre as duas datas, inclusive, arquivadas também. Sem o
     * SALDO_INICIAL, que é um ajuste do app. Do mais novo para o mais antigo: por data e, na mesma data, por ordem
     * de criação.
     */
    List<Lancamento> listarPorPeriodo(LocalDate inicio, LocalDate fim, UUID userId);

    /** As duas linhas de uma transferência. */
    List<Lancamento> listarPorTransferencia(UUID transferenciaId, UUID userId);

    /**
     * A conta da outra linha de uma transferência: de onde veio ou para onde foi o dinheiro. {@code
     * incluidoNoSaldoInicial} é a resposta gravada nessa outra linha.
     */
    record OutraConta(
            UUID transferenciaId,
            UUID contaId,
            String nome,
            TipoConta tipo,
            boolean arquivada,
            boolean incluidoNoSaldoInicial) {}

    /**
     * Para cada transferência, a conta da linha que não é de {@code contaId}, arquivada ou não. Uma consulta só
     * para o extrato inteiro; conta e linhas de outro usuário ficam de fora.
     */
    List<OutraConta> buscarOutrasContas(Collection<UUID> transferenciaIds, UUID contaId, UUID userId);

    /**
     * Saldo de cada conta numa consulta só, somando no banco (ADR 0011). Conta sem lançamentos, ou de outro
     * usuário, fica fora do mapa.
     */
    Map<UUID, BigDecimal> calcularSaldos(Collection<UUID> contaIds, UUID userId);

    boolean existeAlemDoSaldoInicial(UUID contaId, UUID userId);

    /** Soma de um mês por categoria e tipo. {@code categoriaId} nulo é o "Sem categoria" daquele tipo. */
    record TotalPorCategoria(UUID categoriaId, TipoLancamento tipo, BigDecimal total) {}

    /**
     * Receitas e despesas entre as duas datas, inclusive, somadas no banco por categoria e tipo. Inclui contas
     * arquivadas, para o total de um mês antigo não mudar; transferência e saldo inicial ficam de fora.
     */
    List<TotalPorCategoria> somarPorCategoria(LocalDate inicio, LocalDate fim, UUID userId);

    /** Soma de um mês por tipo de lançamento. */
    record TotalPorMes(YearMonth mes, TipoLancamento tipo, BigDecimal total) {}

    /**
     * Receitas, despesas e pagamentos de fatura entre as duas datas, inclusive, somados no banco por mês e tipo.
     * Inclui contas arquivadas; transferência e saldo inicial ficam de fora. Mês sem nada não vem.
     */
    List<TotalPorMes> somarPorMes(LocalDate inicio, LocalDate fim, UUID userId);

    /** Soma das entradas de transferência de um mês, separada pelos tipos da conta de origem e da de destino. */
    record EntradasPorMes(YearMonth mes, TipoConta origem, TipoConta destino, BigDecimal total) {}

    /**
     * Linhas de entrada das transferências entre as duas datas, inclusive, somadas no banco por mês e pelos tipos das
     * duas contas, arquivadas ou não. Quem chama decide o que é investimento, com {@link
     * NaturezaDaTransferencia#entre(TipoConta, TipoConta)}: a regra fica num lugar só.
     */
    List<EntradasPorMes> somarEntradasDeTransferenciaPorMes(LocalDate inicio, LocalDate fim, UUID userId);

    boolean existePorCategoria(UUID categoriaId, UUID userId);

    void salvar(Lancamento lancamento);

    void excluir(Lancamento lancamento);

    void excluirPorConta(UUID contaId, UUID userId);
}
