package br.com.contai.api.painel.dto;

import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.dto.MesDto;

/**
 * Despesas vêm positivas, ao contrário do resto da API: o gráfico compara tamanhos. Mês futuro vem com os três nulos;
 * mês passado ou atual sem nada vem com "0.00".
 */
public record MesResponse(String mes, String receitas, String despesas, String investimentos) {

    public static MesResponse de(MesDto mes) {
        return new MesResponse(
                mes.mes().toString(),
                ValorMonetario.escrever(mes.receitas()),
                ValorMonetario.escrever(mes.despesas()),
                ValorMonetario.escrever(mes.investimentos()));
    }
}
