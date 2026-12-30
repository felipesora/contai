package br.com.contai.application.painel.dto;

import br.com.contai.domain.painel.model.ContasFixas;
import br.com.contai.domain.painel.model.GastoDoDiaADia;
import br.com.contai.domain.painel.model.RespostaDaCompra;
import java.math.BigDecimal;
import java.time.YearMonth;

/** A resposta de "Posso comprar?" e os números que levaram a ela. */
public record PossoComprarDto(RespostaDaCompra resposta, Considerado considerado) {

    /**
     * @param parcelasExistentes nulo sem cartão: não há percentual da renda para explicar
     * @param limiteDisponivel nulo sem cartão ou sem limite cadastrado
     * @param gasto nulo com pouco tempo de uso
     */
    public record Considerado(
            BigDecimal saldoAtual,
            ContasFixas fixas,
            ParcelasExistentes parcelasExistentes,
            BigDecimal limiteDisponivel,
            GastoDoDiaADia gasto,
            int diasDeUso) {}

    /**
     * As parcelas que a pessoa já tem, em todos os cartões, nas faturas ainda não pagas de um mês. Com o valor da compra,
     * dão o percentual da renda em 1x.
     *
     * @param mes o da primeira fatura em que a compra entraria
     * @param valor positivo; zero se não há parcela nesse mês
     */
    public record ParcelasExistentes(YearMonth mes, BigDecimal valor) {}
}
