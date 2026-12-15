package br.com.contai.domain.lancamento.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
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

    /** {@code valor} é positivo: o quanto sai da origem e entra no destino. */
    public static Transferencia criar(
            UUID userId,
            UUID contaOrigemId,
            UUID contaDestinoId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Clock clock) {
        if (contaOrigemId.equals(contaDestinoId)) {
            throw new RegraDeNegocioException("A conta de origem e a de destino precisam ser diferentes.");
        }
        BigDecimal emCentavos = Dinheiro.validar(valor);
        if (emCentavos.signum() <= 0) {
            throw new RegraDeNegocioException("O valor da transferência precisa ser maior que zero.");
        }
        UUID transferenciaId = UUID.randomUUID();
        return new Transferencia(
                Lancamento.criarLinhaDeTransferencia(
                        userId, contaOrigemId, emCentavos.negate(), data, descricao, transferenciaId, clock),
                Lancamento.criarLinhaDeTransferencia(
                        userId, contaDestinoId, emCentavos, data, descricao, transferenciaId, clock));
    }

    public UUID transferenciaId() {
        return saida.getTransferenciaId();
    }
}
