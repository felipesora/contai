package br.com.contai.domain.investimento.model;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Calcula os números de um produto a partir de todos os lançamentos e valores informados dele (ADR 0030). A soma dos
 * lançamentos não serve: ela não sabe quanto o produto rendeu.
 */
public class CalculoDoProduto {

    /** Do mais novo para o mais antigo. No mesmo dia e instante, o lançamento é o mais novo: ver {@link #veioDepois}. */
    private static final Comparator<Evento> MAIS_NOVO_PRIMEIRO = Comparator.comparing(Evento::data)
            .thenComparing(Evento::registradoEm)
            .thenComparing(evento -> evento.lancamento() != null)
            .reversed();

    private final List<Lancamento> lancamentos;
    /** Do mais antigo para o mais novo. Só existe um por dia, então a data basta. */
    private final List<ValorInformado> valores;

    public CalculoDoProduto(List<Lancamento> lancamentos, List<ValorInformado> valores) {
        this.lancamentos = List.copyOf(lancamentos);
        this.valores = valores.stream()
                .sorted(Comparator.comparing(ValorInformado::data))
                .toList();
    }

    public NumerosDoInvestimento numeros() {
        BigDecimal aplicado = aplicadoInicial().add(somar(l -> eTransferencia(l) && entrou(l)));
        BigDecimal resgatado = somar(l -> eTransferencia(l) && !entrou(l)).negate();
        BigDecimal valorAtual = valorAtual();
        BigDecimal rendimento =
                valores.isEmpty() ? null : valorAtual.add(resgatado).subtract(aplicado);
        return new NumerosDoInvestimento(valorAtual, aplicado, resgatado, rendimento);
    }

    public BigDecimal aplicadoInicial() {
        return somar(l -> l.getTipo() == TipoLancamento.SALDO_INICIAL);
    }

    /** A data do último valor informado, ou nulo se não houver nenhum. */
    public LocalDate atualizadoEm() {
        return valores.isEmpty() ? null : valores.getLast().data();
    }

    /** O valor informado menos o que o produto valia logo antes dele. No primeiro, é a diferença para os lançamentos. */
    public BigDecimal variacao(ValorInformado valor) {
        int posicao = valores.indexOf(valor);
        if (posicao < 0) {
            throw new IllegalArgumentException("O valor " + valor.id() + " não é deste produto.");
        }
        BigDecimal antes;
        if (posicao == 0) {
            antes = somar(l -> !veioDepois(l, valor));
        } else {
            ValorInformado anterior = valores.get(posicao - 1);
            antes = anterior.valor().add(somar(l -> veioDepois(l, anterior) && !veioDepois(l, valor)));
        }
        return valor.valor().subtract(antes);
    }

    /** O valor atual é negativo e piorou. Um produto que já era negativo aceita o que não o piora. */
    public boolean ficouNegativo(CalculoDoProduto antes) {
        BigDecimal valorAtual = valorAtual();
        return valorAtual.signum() < 0 && valorAtual.compareTo(antes.valorAtual()) < 0;
    }

    /** A linha deste produto na transferência, se ela for dele. */
    public Optional<Lancamento> movimentacao(UUID transferenciaId) {
        return lancamentos.stream()
                .filter(l -> transferenciaId.equals(l.getTransferenciaId()))
                .findFirst();
    }

    /**
     * Quanto o produto valia no dia de um lançamento, logo depois dele. O valor atual não basta para conferir um resgate:
     * o que vem antes do último valor informado não o muda, e qualquer resgate atrasado passaria.
     */
    public BigDecimal valorLogoApos(Lancamento lancamento) {
        Predicate<Lancamento> ateEle = l -> l.getTipo() == TipoLancamento.SALDO_INICIAL || !eDepoisDe(l, lancamento);
        return valores.stream()
                .filter(v -> veioDepois(lancamento, v))
                .reduce((anterior, seguinte) -> seguinte)
                .map(base -> base.valor().add(somar(ateEle.and(l -> veioDepois(l, base)))))
                .orElseGet(() -> somar(ateEle));
    }

    public boolean temRegistroDepoisDe(LocalDate data) {
        return historico().stream().anyMatch(evento -> evento.data().isAfter(data));
    }

    public Optional<ValorInformado> valorDoDia(LocalDate data) {
        return valores.stream().filter(v -> v.data().isEqual(data)).findFirst();
    }

    public Optional<ValorInformado> valorInformado(UUID valorId) {
        return valores.stream().filter(v -> v.id().equals(valorId)).findFirst();
    }

    private static boolean eDepoisDe(Lancamento lancamento, Lancamento outro) {
        int dias = lancamento.getData().compareTo(outro.getData());
        return dias > 0 || (dias == 0 && lancamento.getCriadoEm().isAfter(outro.getCriadoEm()));
    }

    /** Um item do histórico: ou um lançamento ou um valor informado; o outro é nulo. */
    public record Evento(Lancamento lancamento, ValorInformado valor) {

        private LocalDate data() {
            return lancamento != null ? lancamento.getData() : valor.data();
        }

        private Instant registradoEm() {
            return lancamento != null ? lancamento.getCriadoEm() : valor.informadoEm();
        }
    }

    /** Do mais novo para o mais antigo, sem o SALDO_INICIAL, que é o {@link #aplicadoInicial}. */
    public List<Evento> historico() {
        Stream<Evento> movimentos = lancamentos.stream()
                .filter(l -> l.getTipo() != TipoLancamento.SALDO_INICIAL)
                .map(l -> new Evento(l, null));
        Stream<Evento> informados = valores.stream().map(v -> new Evento(null, v));
        return Stream.concat(movimentos, informados).sorted(MAIS_NOVO_PRIMEIRO).toList();
    }

    private BigDecimal valorAtual() {
        if (valores.isEmpty()) {
            return somar(l -> true);
        }
        ValorInformado ultimo = valores.getLast();
        return ultimo.valor().add(somar(l -> veioDepois(l, ultimo)));
    }

    /**
     * No mesmo dia, vale a ordem em que foram registrados. No mesmo instante, o lançamento vem depois: é o resgate total,
     * que grava o valor e a transferência juntos.
     *
     * <p>O SALDO_INICIAL nunca vem depois. "Corrigir saldo de hoje" pode levar a data dele para depois de um valor
     * informado, e o mesmo dinheiro contaria duas vezes.
     */
    private static boolean veioDepois(Lancamento lancamento, ValorInformado valor) {
        if (lancamento.getTipo() == TipoLancamento.SALDO_INICIAL) {
            return false;
        }
        int dias = lancamento.getData().compareTo(valor.data());
        return dias > 0 || (dias == 0 && !lancamento.getCriadoEm().isBefore(valor.informadoEm()));
    }

    private BigDecimal somar(Predicate<Lancamento> filtro) {
        return lancamentos.stream().filter(filtro).map(Lancamento::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static boolean eTransferencia(Lancamento lancamento) {
        return lancamento.getTipo() == TipoLancamento.TRANSFERENCIA;
    }

    private static boolean entrou(Lancamento lancamento) {
        return lancamento.getValor().signum() > 0;
    }
}
