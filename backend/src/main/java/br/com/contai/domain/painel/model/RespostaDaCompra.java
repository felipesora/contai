package br.com.contai.domain.painel.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Se a compra cabe e como pagar (ADR 0031).
 *
 * @param recomendada nula se nenhuma opção cabe
 * @param contaNegativaEm só em {@link Situacao#CONTA_NEGATIVA}: o dia do menor saldo, sem a compra
 * @param cabeAVistaEm só em {@link Situacao#ESPERAR}, e nulo também se não há data ou se o gasto não é conhecido
 * @param rendimentoParcelando só com a recomendada à vista, e se for relevante
 * @param opcoes à vista, 1x, 2x... Vazia em {@link Situacao#SEM_RENDA}
 */
public record RespostaDaCompra(
        Situacao situacao,
        OpcaoDePagamento recomendada,
        LocalDate contaNegativaEm,
        LocalDate cabeAVistaEm,
        List<Aviso> avisos,
        RendimentoParcelando rendimentoParcelando,
        List<OpcaoDePagamento> opcoes) {

    /** Vale a primeira que for verdadeira. */
    public enum Situacao {
        SEM_RENDA,
        /** O saldo já fica negativo sem a compra. */
        CONTA_NEGATIVA,
        ESPERAR,
        /** Pouco tempo de uso para conhecer o gasto do dia a dia: mostra a conta, sem recomendar. */
        SO_MOSTRA,
        RECOMENDA
    }

    public enum Aviso {
        POUCO_USO,
        GASTO_BAIXO,
        APERTADO,
        RECEITA_ATRASADA
    }

    /** Quanto a mais a pessoa teria se parcelasse e deixasse o dinheiro aplicado, em centavos. */
    public record RendimentoParcelando(int parcelas, BigDecimal valor) {}
}
