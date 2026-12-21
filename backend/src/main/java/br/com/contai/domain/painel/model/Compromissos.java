package br.com.contai.domain.painel.model;

import br.com.contai.domain.recorrencia.model.Previsto;
import java.util.List;

/**
 * O que ainda vai entrar ou sair até uma data (ADR 0028). Cada ocorrência e cada fatura aparecem uma vez só, por mais
 * atrasadas que estejam.
 *
 * @param recorrenciasNaConta receitas e despesas de conta não confirmadas nem puladas, de todas as contas, por data
 * @param faturas as não pagas que vencem até a data, de todos os cartões, com as recorrências de cartão dentro delas
 * @param recorrenciasNoCartao as de cartão não confirmadas nem puladas com data até o limite, por data. São as mesmas
 *     que estão dentro das faturas, mas sem depender do vencimento delas: a que cai numa fatura que vence depois do
 *     limite também está aqui
 */
public record Compromissos(
        List<Previsto> recorrenciasNaConta, List<FaturaAPagar> faturas, List<Previsto> recorrenciasNoCartao) {

    public Compromissos {
        recorrenciasNaConta = List.copyOf(recorrenciasNaConta);
        faturas = List.copyOf(faturas);
        recorrenciasNoCartao = List.copyOf(recorrenciasNoCartao);
    }
}
