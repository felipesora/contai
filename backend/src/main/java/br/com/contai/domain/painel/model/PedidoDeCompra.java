package br.com.contai.domain.painel.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Tudo que o {@link AvaliadorDeCompra} precisa, já pronto. Os valores são positivos, menos o saldo, que pode ser
 * negativo, e os movimentos, que têm sinal.
 *
 * @param valorAVista igual a {@code valor} se não há desconto
 * @param rendaMensal zero se não há receita mensal cadastrada
 * @param gasto o do dia a dia, usado só com dias de uso suficientes; pode ser nulo com menos
 * @param movimentos sem a compra. Precisam chegar até {@link LimitesDaCompra#DIAS_DE_PROJECAO_DA_DATA} e até o dia
 *     seguinte ao vencimento da última parcela, para saber se ele é véspera de receber
 * @param formasNoCartao de 1x em diante, em ordem; vazia sem cartão
 * @param parcelasExistentes as das compras parceladas ainda não pagas, de todos os cartões, por mês de referência
 * @param limiteDisponivel nulo sem cartão ou sem limite cadastrado
 * @param cdiAnual 0.1365 é 13,65% ao ano
 */
public record PedidoDeCompra(
        LocalDate hoje,
        BigDecimal valor,
        BigDecimal valorAVista,
        BigDecimal saldoAtual,
        BigDecimal rendaMensal,
        int diasDeUso,
        GastoDoDiaADia gasto,
        List<Movimento> movimentos,
        boolean temReceitaAtrasada,
        List<FormaNoCartao> formasNoCartao,
        Map<YearMonth, BigDecimal> parcelasExistentes,
        BigDecimal limiteDisponivel,
        BigDecimal cdiAnual) {}
