package br.com.contai.application.painel.dto;

import br.com.contai.domain.painel.model.ContasFixas;
import br.com.contai.domain.painel.model.GastoDoDiaADia;
import br.com.contai.domain.painel.model.RespostaDaCompra;
import java.math.BigDecimal;

/** A resposta de "Posso comprar?" e os números que levaram a ela. */
public record PossoComprarDto(RespostaDaCompra resposta, Considerado considerado) {

    /**
     * @param parcelasDoMesAtual positivo: as das compras parceladas nas faturas deste mês ainda não pagas
     * @param limiteDisponivel nulo sem cartão ou sem limite cadastrado
     * @param gasto nulo com pouco tempo de uso
     */
    public record Considerado(
            BigDecimal saldoAtual,
            ContasFixas fixas,
            BigDecimal parcelasDoMesAtual,
            BigDecimal limiteDisponivel,
            GastoDoDiaADia gasto,
            int diasDeUso) {}
}
