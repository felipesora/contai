package br.com.contai.domain.painel.model;

import br.com.contai.domain.fatura.model.ItemDaFatura;
import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * O gasto previsto de cada categoria num mês (ADR 0028), com o sinal das despesas: negativo é gasto, e um estorno o
 * diminui. Recorrência de conta conta pela data; compra, parcela e recorrência de cartão contam pelo vencimento da
 * fatura. Um atrasado fica no mês em que venceu. Receitas não entram.
 */
public final class GastosPrevistos {

    private GastosPrevistos() {}

    /**
     * @param compromissos os pendentes até o último dia do mês, que também trazem os de meses anteriores
     * @return por categoria; a chave nula é o "Sem categoria"
     */
    public static Map<UUID, BigDecimal> doMes(Compromissos compromissos, YearMonth mes) {
        Map<UUID, BigDecimal> porCategoria = new HashMap<>();
        for (Previsto previsto : compromissos.recorrenciasNaConta()) {
            if (previsto.tipo() == TipoMovimento.DESPESA
                    && YearMonth.from(previsto.data()).equals(mes)) {
                porCategoria.merge(previsto.categoriaId(), previsto.valor(), BigDecimal::add);
            }
        }
        for (FaturaAPagar fatura : compromissos.faturas()) {
            if (!YearMonth.from(fatura.vencimento()).equals(mes)) {
                continue;
            }
            for (ItemDaFatura item : fatura.fatura().itens()) {
                porCategoria.merge(item.compra().getCategoriaId(), item.valor(), BigDecimal::add);
            }
            for (Previsto recorrencia : fatura.recorrencias()) {
                porCategoria.merge(recorrencia.categoriaId(), recorrencia.valor(), BigDecimal::add);
            }
        }
        return porCategoria;
    }
}
