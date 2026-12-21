package br.com.contai.domain.cartao.model;

import br.com.contai.domain.shared.model.TipoMovimento;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * As datas das faturas de um cartão e em que fatura cada data cai (ADR 0027). A fatura é identificada pelo mês do
 * vencimento pela regra, mesmo que a data caia em outro mês.
 *
 * @param ajustes por mês de referência. Quem grava um ajuste garante que os fechamentos continuam em ordem.
 */
public record CicloDoCartao(RegrasDoCartao regras, Map<YearMonth, AjusteDeDatas> ajustes) {

    public CicloDoCartao {
        ajustes = Map.copyOf(ajustes);
    }

    public static CicloDoCartao semAjustes(RegrasDoCartao regras) {
        return new CicloDoCartao(regras, Map.of());
    }

    public DatasDaFatura datasDe(YearMonth mes) {
        return new DatasDaFatura(fechamentoDe(mes), vencimentoDe(mes));
    }

    /**
     * A primeira fatura que fecha depois da data: no dia do fechamento, a compra já vai para a próxima. Com a data de
     * hoje, é a fatura aberta.
     */
    public YearMonth faturaDe(LocalDate data) {
        YearMonth mes = YearMonth.from(data);
        // Anda nos dois sentidos porque um ajuste pode afastar o fechamento do mês da regra
        while (fechamentoDe(mes.minusMonths(1)).isAfter(data)) {
            mes = mes.minusMonths(1);
        }
        while (!fechamentoDe(mes).isAfter(data)) {
            mes = mes.plusMonths(1);
        }
        return mes;
    }

    /**
     * A fatura aberta e, antes dela, as que já fecharam e ainda não venceram, em ordem. Quase sempre são uma ou duas.
     * São três só quando o fim de semana ou um feriado junta no mesmo dia o vencimento de uma e o fechamento da outra:
     * num cartão que fecha 1 e vence 31, acontece em 01/02/2027.
     */
    public List<YearMonth> faturasAVencer(LocalDate hoje) {
        List<YearMonth> meses = new ArrayList<>();
        YearMonth mes = faturaDe(hoje);
        meses.add(mes);
        while (!vencimentoDe(mes.minusMonths(1)).isBefore(hoje)) {
            mes = mes.minusMonths(1);
            meses.addFirst(mes);
        }
        return meses;
    }

    private LocalDate fechamentoDe(YearMonth mes) {
        AjusteDeDatas ajuste = ajustes.get(mes);
        if (ajuste != null && ajuste.fechamento() != null) {
            return ajuste.fechamento();
        }
        YearMonth mesDoFechamento = regras.fechaNoMesDoVencimento() ? mes : mes.minusMonths(1);
        return regras.fechamento().dataEm(mesDoFechamento, TipoMovimento.DESPESA);
    }

    private LocalDate vencimentoDe(YearMonth mes) {
        AjusteDeDatas ajuste = ajustes.get(mes);
        if (ajuste != null && ajuste.vencimento() != null) {
            return ajuste.vencimento();
        }
        return regras.vencimento().dataEm(mes, TipoMovimento.DESPESA);
    }
}
