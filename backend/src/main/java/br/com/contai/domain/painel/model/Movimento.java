package br.com.contai.domain.painel.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Dinheiro que ainda vai entrar (positivo) ou sair (negativo) do saldo num dia. */
public record Movimento(LocalDate data, BigDecimal valor, Tipo tipo) {

    public enum Tipo {
        RECEITA,
        DESPESA,
        FATURA
    }
}
