package br.com.contai.domain.painel.model;

import br.com.contai.domain.recorrencia.model.Previsto;
import java.util.List;

/**
 * O que ainda vai entrar ou sair até uma data (ADR 0028). Cada ocorrência e cada fatura aparecem uma vez só, por mais
 * atrasadas que estejam.
 *
 * @param recorrenciasNaConta receitas e despesas de conta não confirmadas nem puladas, de todas as contas, por data
 * @param faturas as não pagas que vencem até a data, de todos os cartões, com as recorrências de cartão dentro delas
 */
public record Compromissos(List<Previsto> recorrenciasNaConta, List<FaturaAPagar> faturas) {

    public Compromissos {
        recorrenciasNaConta = List.copyOf(recorrenciasNaConta);
        faturas = List.copyOf(faturas);
    }
}
