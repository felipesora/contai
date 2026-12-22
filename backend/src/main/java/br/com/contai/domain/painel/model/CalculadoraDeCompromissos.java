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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    /**
     * A fatura que recebe as compras de hoje, de cada cartão, com as recorrências que ainda devem cair nela. É o mesmo
     * cálculo do {@link #ate}, para o número bater com o saldo previsto. O cartão com a fatura atual já paga ou quitada
     * fica de fora: não há mais o que prever nela. Acontece quando a pessoa paga a fatura e depois adia o fechamento.
     *
     * @param cartoes só aqueles de que se quer a fatura
     */
    public static List<FaturaAPagar> nasFaturasAtuais(
            List<Recorrencia> recorrencias,
            List<Ocorrencia> ocorrencias,
            List<Cartao> cartoes,
            List<Compra> compras,
            List<FaturaGravada> gravadas,
            LocalDate hoje) {
        Map<UUID, List<FaturaGravada>> gravadasPorCartao =
                gravadas.stream().collect(Collectors.groupingBy(FaturaGravada::cartaoId));
        Map<UUID, YearMonth> atuais = new HashMap<>();
        // Uma fatura fecha antes de vencer ou no mesmo dia: o último vencimento alcança as recorrências de todas
        LocalDate limite = hoje;
        for (Cartao cartao : cartoes) {
            FaturasDoCartao faturas =
                    FaturasDoCartao.de(cartao, gravadasPorCartao.getOrDefault(cartao.getId(), List.of()));
            YearMonth atual = faturas.atual(hoje);
            atuais.put(cartao.getId(), atual);
            LocalDate vencimento = faturas.ciclo().datasDe(atual).vencimento();
            if (vencimento.isAfter(limite)) {
                limite = vencimento;
            }
        }
        return ate(recorrencias, ocorrencias, cartoes, compras, gravadas, limite, hoje).faturas().stream()
                .filter(f -> f.fatura().mesReferencia().equals(atuais.get(f.cartaoId())))
                .toList();
    }

    private static List<FaturaAPagar> faturasDoCartao(
            UUID cartaoId,
            FaturasDoCartao faturas,
            List<Compra> compras,
            List<Previsto> recorrencias,
            LocalDate limite,
            LocalDate hoje) {
        Map<YearMonth, List<Previsto>> recorrenciasPorFatura = new HashMap<>();
        Set<YearMonth> naoMudam = new HashSet<>(faturas.pagas());
        naoMudam.addAll(faturas.quitadas(compras).keySet());
        for (Previsto recorrencia : recorrencias) {
            YearMonth mes = faturaDaRecorrencia(faturas, naoMudam, recorrencia.data(), hoje);
            recorrenciasPorFatura.computeIfAbsent(mes, m -> new ArrayList<>()).add(recorrencia);
        }

        // Um ajuste pode levar o vencimento para o mês seguinte ao de referência, nunca para mais longe
        YearMonth ultima = YearMonth.from(limite).plusMonths(1);
        List<FaturaAPagar> aPagar = new ArrayList<>();
        BigDecimal credito = BigDecimal.ZERO.setScale(2);
        for (Fatura fatura : faturas.calcularAte(ultima, compras, hoje)) {
            if (fatura.situacao() == SituacaoFatura.PAGA) {
                credito = BigDecimal.ZERO.setScale(2);
                continue;
            }
            List<Previsto> nela = recorrenciasPorFatura.getOrDefault(fatura.mesReferencia(), List.of());
            FaturaAPagar prevista = new FaturaAPagar(cartaoId, fatura, nela, credito);
            credito = Fatura.creditoDe(prevista.totalPrevisto());
            // A quitada junto com uma paga já entrou no pago, com as compras dela
            if (fatura.quitadaNa() == null && !prevista.vencimento().isAfter(limite)) {
                aPagar.add(prevista);
            }
        }
        return aPagar;
    }

    /**
     * A fatura da data, como na confirmação. Se ela não muda mais, ou é anterior à primeira do cartão, a confirmação não
     * caberia nela: conta na fatura atual, ou na próxima que aceita.
     */
    private static YearMonth faturaDaRecorrencia(
            FaturasDoCartao faturas, Set<YearMonth> naoMudam, LocalDate data, LocalDate hoje) {
        YearMonth mes = faturas.ciclo().faturaDe(data);
        if (!mes.isBefore(faturas.primeira()) && !naoMudam.contains(mes)) {
            return mes;
        }
        mes = faturas.atual(hoje);
        while (naoMudam.contains(mes)) {
            mes = mes.plusMonths(1);
        }
        return mes;
    }
}
