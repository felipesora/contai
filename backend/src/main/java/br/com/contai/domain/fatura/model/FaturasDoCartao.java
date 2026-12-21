package br.com.contai.domain.fatura.model;

import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.DatasDaFatura;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * As faturas de um cartão e as regras entre elas (ADR 0027): em qual uma compra pode entrar, e até onde uma data pode
 * ser ajustada. Nenhuma compra entra numa fatura paga nem sai dela, e nenhuma cai antes da primeira fatura do cartão.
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

    /** Da primeira até a última com parcelas, e pelo menos até a atual. */
    public List<Fatura> calcular(List<Compra> compras, LocalDate hoje) {
        YearMonth ultima = atual(hoje);
        for (Compra compra : compras) {
            if (compra.getUltimaFatura().isAfter(ultima)) {
                ultima = compra.getUltimaFatura();
            }
        }
        List<Fatura> faturas = new ArrayList<>();
        for (YearMonth mes = primeira; !mes.isAfter(ultima); mes = mes.plusMonths(1)) {
            faturas.add(calcular(mes, compras, hoje));
        }
        return faturas;
    }

    public Fatura calcular(YearMonth mes, List<Compra> compras, LocalDate hoje) {
        return Fatura.calcular(ciclo, mes, compras, pagas.contains(mes), hoje);
    }

    /** A aberta, ou a primeira do cartão se uma mudança nas datas deixou a aberta antes dela. */
    public YearMonth atual(LocalDate hoje) {
        YearMonth aberta = ciclo.faturaDe(hoje);
        return aberta.isBefore(primeira) ? primeira : aberta;
    }

    /** Como ficariam com o ajuste, que precisa manter os fechamentos em ordem e não fechar depois de vencer. */
    public FaturasDoCartao comAjuste(YearMonth mes, AjusteDeDatas ajuste) {
        if (pagas.contains(mes)) {
            throw new RegraDeNegocioException(
                    "A fatura de " + formatar(mes) + " já foi paga, e as datas dela não mudam.");
        }
        Map<YearMonth, AjusteDeDatas> ajustes = new HashMap<>(ciclo.ajustes());
        ajustes.put(mes, ajuste);
        CicloDoCartao novo = new CicloDoCartao(ciclo.regras(), ajustes);
        if (!fechaEntreAsVizinhas(novo, mes)) {
            LocalDate anterior = novo.datasDe(mes.minusMonths(1)).fechamento();
            LocalDate seguinte = novo.datasDe(mes.plusMonths(1)).fechamento();
            throw new RegraDeNegocioException("O fechamento deve ficar depois de " + formatar(anterior) + " e antes de "
                    + formatar(seguinte) + ", os das faturas vizinhas.");
        }
        if (fechaDepoisDeVencer(novo, mes)) {
            throw new RegraDeNegocioException("O fechamento não pode ser depois do vencimento.");
        }
        return new FaturasDoCartao(primeira, novo, pagas);
    }

    /**
     * Os meses com ajuste que não serve mais depois que as datas do cartão mudam, porque tiraria os fechamentos de
     * ordem ou fecharia depois de vencer. Tirar um ajuste pode mudar o vizinho, então confere de novo até não sobrar
     * nenhum.
     */
    public Set<YearMonth> ajustesQueNaoCabem() {
        Map<YearMonth, AjusteDeDatas> restantes = new TreeMap<>(ciclo.ajustes());
        Set<YearMonth> naoCabem = new HashSet<>();
        boolean mudou = true;
        while (mudou) {
            mudou = false;
            for (YearMonth mes : List.copyOf(restantes.keySet())) {
                CicloDoCartao atual = new CicloDoCartao(ciclo.regras(), restantes);
                boolean temAjuste = !restantes.get(mes).equals(AjusteDeDatas.NENHUM);
                if (temAjuste && (!fechaEntreAsVizinhas(atual, mes) || fechaDepoisDeVencer(atual, mes))) {
                    restantes.remove(mes);
                    naoCabem.add(mes);
                    mudou = true;
                }
            }
        }
        return naoCabem;
    }

    private static boolean fechaEntreAsVizinhas(CicloDoCartao ciclo, YearMonth mes) {
        LocalDate fechamento = ciclo.datasDe(mes).fechamento();
        LocalDate anterior = ciclo.datasDe(mes.minusMonths(1)).fechamento();
        LocalDate seguinte = ciclo.datasDe(mes.plusMonths(1)).fechamento();
        return fechamento.isAfter(anterior) && fechamento.isBefore(seguinte);
    }

    private static boolean fechaDepoisDeVencer(CicloDoCartao ciclo, YearMonth mes) {
        DatasDaFatura datas = ciclo.datasDe(mes);
        return datas.fechamento().isAfter(datas.vencimento());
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

    /** Para uma compra nova ou já mudada. */
    public void exigirQueAceita(Compra compra) {
        exigirDepoisDaPrimeira(compra);
        exigirNenhumaPaga(compra);
    }

    private void exigirDepoisDaPrimeira(Compra compra) {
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

    private static String formatar(LocalDate data) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy").format(data);
    }

    private static String formatar(YearMonth mes) {
        return "%02d/%d".formatted(mes.getMonthValue(), mes.getYear());
    }
}
