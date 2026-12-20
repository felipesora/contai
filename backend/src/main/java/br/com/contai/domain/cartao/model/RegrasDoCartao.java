package br.com.contai.domain.cartao.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;

/**
 * Em que dia o cartão fecha e em que dia vence (ADR 0027). As duas regras contam do mesmo jeito, por dia do mês ou por
 * dia útil: misturar poderia fazer a fatura fechar depois de vencer.
 */
public record RegrasDoCartao(RegraDeData fechamento, RegraDeData vencimento) {

    private static final int NUMERO_DO_ULTIMO_DIA = 31;

    public RegrasDoCartao {
        if (fechamento == null) {
            throw new RegraDeNegocioException("Informe o dia em que o cartão fecha.");
        }
        if (vencimento == null) {
            throw new RegraDeNegocioException("Informe o dia em que o cartão vence.");
        }
        if (isDiaUtil(fechamento) != isDiaUtil(vencimento)) {
            throw new RegraDeNegocioException(
                    "O fechamento e o vencimento devem ser os dois por dia útil ou os dois por dia do mês.");
        }
        if (numero(fechamento) == numero(vencimento)) {
            throw new RegraDeNegocioException("O fechamento e o vencimento não podem ser no mesmo dia.");
        }
    }

    /**
     * Se a fatura fecha no mesmo mês em que vence, ou no anterior. Compara os números das regras, e não as datas: num
     * cartão que fecha 9 e vence 10, o fim de semana pode levar os dois para o dia 11, e nem por isso o fechamento
     * muda de mês.
     */
    boolean fechaNoMesDoVencimento() {
        return numero(fechamento) < numero(vencimento);
    }

    private static boolean isDiaUtil(RegraDeData regra) {
        return regra.tipo() == TipoRegraDeData.DIA_UTIL;
    }

    private static int numero(RegraDeData regra) {
        return regra.tipo() == TipoRegraDeData.ULTIMO_DIA ? NUMERO_DO_ULTIMO_DIA : regra.numero();
    }
}
