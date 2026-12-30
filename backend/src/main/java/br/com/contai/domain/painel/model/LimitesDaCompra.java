package br.com.contai.domain.painel.model;

import java.math.BigDecimal;

/** Os números da regra de "Posso comprar?", num lugar só. A ADR 0031 diz de onde vem cada um. */
public final class LimitesDaCompra {

    /** Antes disso, o app não conhece o gasto do dia a dia e só mostra a conta. */
    public static final int DIAS_PARA_RECOMENDAR = 30;

    /** O gasto do dia a dia é a média de no máximo estes dias; com menos dias de uso, a resposta avisa. */
    public static final int DIAS_DE_HISTORICO = 90;

    /** O saldo é projetado pelo menos até aqui, mesmo sem parcelas. */
    public static final int DIAS_DE_PROJECAO = 90;

    /** Até quando se procura um dia em que a compra caiba à vista. */
    public static final int DIAS_PROCURANDO_DATA = 180;

    /** Até quando o saldo precisa aguentar a compra à vista feita num desses dias. */
    public static final int DIAS_DE_PROJECAO_DA_DATA = DIAS_PROCURANDO_DATA + DIAS_DE_PROJECAO;

    /** Com menos do que estes dias de gasto no pior dia, a compra cabe, mas fica apertada. */
    public static final int DIAS_DE_FOLGA = 7;

    public static final BigDecimal PERCENTUAL_MAXIMO_DA_RENDA = new BigDecimal("30");

    /** Gasto mensal abaixo disto indica que a pessoa não registra tudo o que gasta. */
    public static final BigDecimal PERCENTUAL_DE_GASTO_BAIXO = new BigDecimal("10");

    public static final int MAXIMO_DE_PARCELAS = 12;

    public static final int MESES_DO_GRAFICO = 6;

    public static final BigDecimal MENOR_RENDIMENTO = new BigDecimal("1.00");

    private LimitesDaCompra() {}
}
