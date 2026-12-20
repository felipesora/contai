package br.com.contai.domain.recorrencia.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;
import java.util.UUID;

/**
 * O que aconteceu com o previsto de um mês de referência (ADR 0026): confirmado, pulado ou com a data ajustada. Só
 * existe linha quando algo aconteceu; sem lançamento, sem pulo e sem ajuste, ela vale como pendente, igual a não ter
 * linha. É o caso de quando o lançamento confirmado é excluído.
 */
public class Ocorrencia {

    private UUID id;
    private UUID userId;
    private UUID recorrenciaId;
    private YearMonth mesReferencia;
    private UUID lancamentoId;
    private UUID compraId;
    private boolean pulada;
    private LocalDate dataAjustada;
    private Instant criadoEm;

    private Ocorrencia() {}

    /** Quem chama já conferiu que o mês de referência existe na recorrência. */
    public static Ocorrencia nova(UUID userId, UUID recorrenciaId, YearMonth mesReferencia, Clock clock) {
        Ocorrencia o = new Ocorrencia();
        o.id = UUID.randomUUID();
        o.userId = userId;
        o.recorrenciaId = recorrenciaId;
        o.mesReferencia = mesReferencia;
        o.criadoEm = Instant.now(clock);
        return o;
    }

    public static Ocorrencia reconstituir(
            UUID id,
            UUID userId,
            UUID recorrenciaId,
            YearMonth mesReferencia,
            UUID lancamentoId,
            UUID compraId,
            boolean pulada,
            LocalDate dataAjustada,
            Instant criadoEm) {
        Ocorrencia o = new Ocorrencia();
        o.id = id;
        o.userId = userId;
        o.recorrenciaId = recorrenciaId;
        o.mesReferencia = mesReferencia;
        o.lancamentoId = lancamentoId;
        o.compraId = compraId;
        o.pulada = pulada;
        o.dataAjustada = dataAjustada;
        o.criadoEm = criadoEm;
        return o;
    }

    /** Com um lançamento, na conta, ou com uma compra, no cartão. */
    public boolean isConfirmada() {
        return lancamentoId != null || compraId != null;
    }

    /** Não aconteceu naquele mês. Pular de novo não muda nada. */
    public void pular() {
        if (isConfirmada()) {
            throw new RegraDeNegocioException("Este mês já foi confirmado e não pode ser pulado.");
        }
        this.pulada = true;
    }

    /**
     * Liga o mês ao lançamento criado. A data ajustada fica: se o lançamento for excluído, o previsto volta com ela
     * (ADR 0026).
     */
    public void confirmar(UUID lancamentoId) {
        exigirConfirmavel();
        this.lancamentoId = Objects.requireNonNull(lancamentoId);
    }

    /** Como o {@link #confirmar}, no cartão: se a compra for excluída, o previsto volta a esperar confirmação. */
    public void confirmarComCompra(UUID compraId) {
        exigirConfirmavel();
        this.compraId = Objects.requireNonNull(compraId);
    }

    private void exigirConfirmavel() {
        if (isConfirmada()) {
            throw new RegraDeNegocioException("Este mês já foi confirmado.");
        }
        if (pulada) {
            throw new RegraDeNegocioException("Este mês foi pulado. Desfaça o pulo para confirmar.");
        }
    }

    /** Volta a esperar confirmação. Sem pulo, não muda nada. */
    public void desfazerPulo() {
        this.pulada = false;
    }

    /**
     * A data só daquele mês; nula volta para a regra. Fica a no máximo um mês do mês de referência: para janeiro,
     * de 01/12 a 28/02. Mais longe que isso, a ocorrência pareceria ser de outro mês.
     */
    public void ajustarData(LocalDate data) {
        if (isConfirmada()) {
            String onde = compraId == null ? "no lançamento" : "na compra";
            throw new RegraDeNegocioException("Este mês já foi confirmado: mude a data " + onde + ".");
        }
        if (pulada) {
            throw new RegraDeNegocioException("Este mês foi pulado. Desfaça o pulo para ajustar a data.");
        }
        if (data != null) {
            LocalDate primeira = mesReferencia.minusMonths(1).atDay(1);
            LocalDate ultima = mesReferencia.plusMonths(1).atEndOfMonth();
            if (data.isBefore(primeira) || data.isAfter(ultima)) {
                throw new RegraDeNegocioException(
                        "A data ajustada deve ficar a no máximo um mês do mês de referência: de " + formatar(primeira)
                                + " a " + formatar(ultima) + ".");
            }
        }
        this.dataAjustada = data;
    }

    private static String formatar(LocalDate data) {
        return "%02d/%02d/%d".formatted(data.getDayOfMonth(), data.getMonthValue(), data.getYear());
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getRecorrenciaId() {
        return recorrenciaId;
    }

    public YearMonth getMesReferencia() {
        return mesReferencia;
    }

    public UUID getLancamentoId() {
        return lancamentoId;
    }

    public UUID getCompraId() {
        return compraId;
    }

    public boolean isPulada() {
        return pulada;
    }

    public LocalDate getDataAjustada() {
        return dataAjustada;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
