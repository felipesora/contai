package br.com.contai.domain.cartao.model;

import java.time.LocalDate;

/** As datas que a pessoa escolheu para uma fatura, no lugar das calculadas. Nula, vale a da regra. */
public record AjusteDeDatas(LocalDate fechamento, LocalDate vencimento) {

    public static final AjusteDeDatas NENHUM = new AjusteDeDatas(null, null);
}
