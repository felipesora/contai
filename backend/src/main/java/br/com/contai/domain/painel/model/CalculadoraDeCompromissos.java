package br.com.contai.domain.painel.model;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.model.SituacaoFatura;
import br.com.contai.domain.recorrencia.model.CalculadoraDePrevistos;
import br.com.contai.domain.recorrencia.model.Ocorrencia;
import br.com.contai.domain.recorrencia.model.Previsto;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Junta os compromissos pendentes até uma data (ADR 0028): recorrências de conta pela data delas, e faturas pelo
 * vencimento, com as recorrências de cartão dentro. Java puro e sem relógio: {@code hoje} vem de quem chama. Usa os
 * cálculos que já existem, o dos previstos e o da fatura, sem uma segunda versão deles.
 */
public final class CalculadoraDeCompromissos {

    private static final Comparator<FaturaAPagar> POR_VENCIMENTO = Comparator.comparing(FaturaAPagar::vencimento)
            .thenComparing(f -> f.cartaoId().toString());

    private CalculadoraDeCompromissos() {}

    /**
     * @param recorrencias todas as do usuário, inclusive as encerradas
     * @param ocorrencias todas as linhas de ocorrência do usuário
     * @param cartoes todos os do usuário, arquivados também
     * @param compras todas as compras desses cartões
     * @param gravadas as faturas gravadas desses cartões
     * @param limite o último dia, inclusive
     */
    public static Compromissos ate(
            List<Recorrencia> recorrencias,
            List<Ocorrencia> ocorrencias,
            List<Cartao> cartoes,
            List<Compra> compras,
            List<FaturaGravada> gravadas,
            LocalDate limite,
            LocalDate hoje) {
        List<Previsto> pendentes = CalculadoraDePrevistos.pendentesAte(recorrencias, ocorrencias, limite, hoje);
        List<Previsto> naConta =
                pendentes.stream().filter(p -> p.contaId() != null).toList();
        List<Previsto> recorrenciasNoCartao =
                pendentes.stream().filter(p -> p.cartaoId() != null).toList();
        Map<UUID, List<Previsto>> noCartao =
                recorrenciasNoCartao.stream().collect(Collectors.groupingBy(Previsto::cartaoId));
        Map<UUID, List<Compra>> comprasPorCartao = compras.stream().collect(Collectors.groupingBy(Compra::getCartaoId));
        Map<UUID, List<FaturaGravada>> gravadasPorCartao =
                gravadas.stream().collect(Collectors.groupingBy(FaturaGravada::cartaoId));

        List<FaturaAPagar> faturas = new ArrayList<>();
        for (Cartao cartao : cartoes) {
            UUID id = cartao.getId();
            FaturasDoCartao doCartao = FaturasDoCartao.de(cartao, gravadasPorCartao.getOrDefault(id, List.of()));
            faturas.addAll(faturasDoCartao(
                    id,
                    doCartao,
                    comprasPorCartao.getOrDefault(id, List.of()),
                    noCartao.getOrDefault(id, List.of()),
                    limite,
                    hoje));
        }
        faturas.sort(POR_VENCIMENTO);
        return new Compromissos(naConta, faturas, recorrenciasNoCartao);
    }

    private static List<FaturaAPagar> faturasDoCartao(
            UUID cartaoId,
            FaturasDoCartao faturas,
            List<Compra> compras,
            List<Previsto> recorrencias,
            LocalDate limite,
            LocalDate hoje) {
        Map<YearMonth, List<Previsto>> recorrenciasPorFatura = new HashMap<>();
        for (Previsto recorrencia : recorrencias) {
            YearMonth mes = faturaDaRecorrencia(faturas, recorrencia.data(), hoje);
            recorrenciasPorFatura.computeIfAbsent(mes, m -> new ArrayList<>()).add(recorrencia);
        }

        // Um ajuste pode levar o vencimento para o mês seguinte ao de referência, nunca para mais longe
        YearMonth ultima = YearMonth.from(limite).plusMonths(1);
        List<FaturaAPagar> aPagar = new ArrayList<>();
        for (YearMonth mes = faturas.primeira(); !mes.isAfter(ultima); mes = mes.plusMonths(1)) {
            Fatura fatura = faturas.calcular(mes, compras, hoje);
            if (fatura.situacao() == SituacaoFatura.PAGA
                    || fatura.datas().vencimento().isAfter(limite)) {
                continue;
            }
            aPagar.add(new FaturaAPagar(cartaoId, fatura, recorrenciasPorFatura.getOrDefault(mes, List.of())));
        }
        return aPagar;
    }

    /**
     * A fatura da data, como na confirmação. Se ela já foi paga, ou é anterior à primeira do cartão, a confirmação não
     * caberia nela: conta na fatura atual, ou na próxima não paga.
     */
    private static YearMonth faturaDaRecorrencia(FaturasDoCartao faturas, LocalDate data, LocalDate hoje) {
        YearMonth mes = faturas.ciclo().faturaDe(data);
        if (!mes.isBefore(faturas.primeira()) && !faturas.pagas().contains(mes)) {
            return mes;
        }
        mes = faturas.atual(hoje);
        while (faturas.pagas().contains(mes)) {
            mes = mes.plusMonths(1);
        }
        return mes;
    }
}
