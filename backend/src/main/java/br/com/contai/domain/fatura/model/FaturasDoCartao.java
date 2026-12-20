package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Em que fatura de um cartão uma compra pode entrar (ADR 0027): nenhuma entra numa fatura paga nem sai dela, e nenhuma
 * cai antes da primeira fatura do cartão.
 */
public record FaturasDoCartao(YearMonth primeira, CicloDoCartao ciclo, Set<YearMonth> pagas) {

    public static FaturasDoCartao de(Cartao cartao, List<FaturaGravada> gravadas) {
        Map<YearMonth, AjusteDeDatas> ajustes = new HashMap<>();
        Set<YearMonth> pagas = new HashSet<>();
        for (FaturaGravada gravada : gravadas) {
            ajustes.put(gravada.mesReferencia(), gravada.ajuste());
            if (gravada.isPaga()) {
                pagas.add(gravada.mesReferencia());
            }
        }
        CicloDoCartao ciclo = new CicloDoCartao(cartao.getRegras(), ajustes);
        return new FaturasDoCartao(cartao.getPrimeiraFatura(), ciclo, Set.copyOf(pagas));
    }

    /**
     * A fatura que a pessoa escolheu, que precisa ser a da data, a anterior ou a seguinte.
     *
     * @param atual a fatura em que a compra já está, aceita mesmo longe da data: os valores iniciais e uma mudança nas
     *     datas do cartão podem deixá-la assim. Nula numa compra nova ou quando a data muda
     */
    public YearMonth escolher(LocalDate data, YearMonth escolhida, YearMonth atual) {
        YearMonth daData = ciclo.faturaDe(data);
        boolean vizinha = !escolhida.isBefore(daData.minusMonths(1)) && !escolhida.isAfter(daData.plusMonths(1));
        if (!vizinha && !escolhida.equals(atual)) {
            throw new RegraDeNegocioException("Pela data, a compra é da fatura de " + formatar(daData)
                    + ". Escolha essa, a anterior ou a seguinte.");
        }
        return escolhida;
    }

    /** A da data, a anterior e a seguinte, sem as pagas e sem as anteriores à primeira do cartão. */
    public List<YearMonth> opcoes(LocalDate data) {
        YearMonth daData = ciclo.faturaDe(data);
        List<YearMonth> opcoes = new ArrayList<>();
        for (YearMonth mes : List.of(daData.minusMonths(1), daData, daData.plusMonths(1))) {
            if (!mes.isBefore(primeira) && !pagas.contains(mes)) {
                opcoes.add(mes);
            }
        }
        return opcoes;
    }

    /** Antes de mudar ou excluir, para a compra não sair de uma fatura paga; depois de mudar, para não entrar. */
    public void exigirNenhumaPaga(Compra compra) {
        for (YearMonth mes : meses(compra)) {
            if (pagas.contains(mes)) {
                throw new RegraDeNegocioException("A fatura de " + formatar(mes)
                        + " já foi paga, e as compras dela não mudam. Para corrigir, lance um estorno.");
            }
        }
    }

    public void exigirDepoisDaPrimeira(Compra compra) {
        if (compra.getPrimeiraFatura().isBefore(primeira)) {
            throw new RegraDeNegocioException("A compra cairia na fatura de " + formatar(compra.getPrimeiraFatura())
                    + ", e as faturas deste cartão começam em " + formatar(primeira) + ".");
        }
    }

    /**
     * Depois que as datas mudam, passa para a fatura certa as compras que o app colocou. Ficam onde estão as que a
     * pessoa escolheu e as que sairiam de uma fatura paga, entrariam em uma ou cairiam antes da primeira.
     *
     * @return só as que mudaram, para gravar
     */
    public List<Compra> recalcular(List<Compra> compras) {
        List<Compra> mudadas = new ArrayList<>();
        for (Compra compra : compras) {
            YearMonth nova = ciclo.faturaDe(compra.getData());
            if (compra.isFaturaEscolhida()
                    || nova.equals(compra.getPrimeiraFatura())
                    || nova.isBefore(primeira)
                    || temPaga(meses(compra))
                    || temPaga(meses(nova, compra.getParcelas()))) {
                continue;
            }
            compra.recalcularFatura(nova);
            mudadas.add(compra);
        }
        return mudadas;
    }

    private boolean temPaga(List<YearMonth> meses) {
        return meses.stream().anyMatch(pagas::contains);
    }

    private static List<YearMonth> meses(Compra compra) {
        return meses(compra.getPrimeiraFatura(), compra.getParcelas());
    }

    private static List<YearMonth> meses(YearMonth primeira, int parcelas) {
        List<YearMonth> meses = new ArrayList<>();
        for (int i = 0; i < parcelas; i++) {
            meses.add(primeira.plusMonths(i));
        }
        return meses;
    }

    private static String formatar(YearMonth mes) {
        return "%02d/%d".formatted(mes.getMonthValue(), mes.getYear());
    }
}
