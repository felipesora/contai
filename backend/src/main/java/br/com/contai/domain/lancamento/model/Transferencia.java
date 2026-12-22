package br.com.contai.domain.lancamento.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** As duas linhas de uma transferência (ADR 0022); são gravadas e apagadas juntas, na mesma transação. */
public record Transferencia(Lancamento saida, Lancamento entrada) {

    public Transferencia {
        boolean parValido = saida.getTipo() == TipoLancamento.TRANSFERENCIA
                && entrada.getTipo() == TipoLancamento.TRANSFERENCIA
                && saida.getTransferenciaId().equals(entrada.getTransferenciaId())
                && !saida.getContaId().equals(entrada.getContaId())
                && saida.getValor().signum() < 0
                && saida.getValor().negate().compareTo(entrada.getValor()) == 0;
        if (!parValido) {
            throw new IllegalArgumentException("Par de transferência inconsistente.");
        }
    }

    /**
     * {@code valor} é positivo: o quanto sai da origem e entra no destino. A resposta de "já estava no saldo?" é por
     * conta, porque cada uma tem a sua data de referência (ADR 0022).
     */
    public static Transferencia criar(
            UUID userId,
            UUID contaOrigemId,
            UUID contaDestinoId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoDaOrigem,
            boolean incluidoNoSaldoDoDestino,
            LocalDate hoje,
            Clock clock) {
        if (contaOrigemId.equals(contaDestinoId)) {
            throw new RegraDeNegocioException("A conta de origem e a de destino precisam ser diferentes.");
        }
        BigDecimal emCentavos = valorPositivo(valor);
        Lancamento.exigirDataAteHoje(data, hoje);
        UUID transferenciaId = UUID.randomUUID();
        return new Transferencia(
                Lancamento.criarLinhaDeTransferencia(
                        userId,
                        contaOrigemId,
                        emCentavos.negate(),
                        data,
                        descricao,
                        transferenciaId,
                        incluidoNoSaldoDaOrigem,
                        clock),
                Lancamento.criarLinhaDeTransferencia(
                        userId,
                        contaDestinoId,
                        emCentavos,
                        data,
                        descricao,
                        transferenciaId,
                        incluidoNoSaldoDoDestino,
                        clock));
    }

    /** Remonta o par a partir das duas linhas gravadas, em qualquer ordem. */
    public static Transferencia deLinhas(List<Lancamento> linhas) {
        if (linhas.size() != 2) {
            throw new IllegalArgumentException(
                    "Uma transferência tem exatamente duas linhas, e vieram " + linhas.size());
        }
        Lancamento primeira = linhas.get(0);
        Lancamento segunda = linhas.get(1);
        return primeira.getValor().signum() < 0
                ? new Transferencia(primeira, segunda)
                : new Transferencia(segunda, primeira);
    }

    /**
     * Edita as duas linhas juntas; contas de origem e destino não mudam. {@code incluidoNoSaldoDaOrigem} ou {@code
     * incluidoNoSaldoDoDestino} nulo mantém a resposta gravada, para o saldo não mudar sem aviso.
     */
    public void editar(
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Boolean incluidoNoSaldoDaOrigem,
            Boolean incluidoNoSaldoDoDestino,
            LocalDate hoje) {
        BigDecimal emCentavos = valorPositivo(valor);
        Lancamento.exigirDataAteHoje(data, hoje);
        saida.editarLinhaDeTransferencia(emCentavos.negate(), data, descricao, incluidoNoSaldoDaOrigem);
        entrada.editarLinhaDeTransferencia(emCentavos, data, descricao, incluidoNoSaldoDoDestino);
    }

    private static BigDecimal valorPositivo(BigDecimal valor) {
        BigDecimal emCentavos = Dinheiro.validar(valor);
        if (emCentavos.signum() <= 0) {
            throw new RegraDeNegocioException("O valor da transferência precisa ser maior que zero.");
        }
        return emCentavos;
    }

    public UUID transferenciaId() {
        return saida.getTransferenciaId();
    }
}
