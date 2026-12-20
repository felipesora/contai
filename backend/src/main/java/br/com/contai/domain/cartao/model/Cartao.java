package br.com.contai.domain.cartao.model;

import java.util.UUID;

/** Cartão de crédito (ADR 0027). Por enquanto só o que o cálculo das faturas usa; o cadastro vem na issue #174. */
public class Cartao {

    private UUID id;
    private UUID userId;
    private RegrasDoCartao regras;

    private Cartao() {}

    public static Cartao criar(UUID userId, RegrasDoCartao regras) {
        Cartao c = new Cartao();
        c.id = UUID.randomUUID();
        c.userId = userId;
        c.regras = regras;
        return c;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public RegrasDoCartao getRegras() {
        return regras;
    }
}
