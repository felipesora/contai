package br.com.contai.api.shared.dto;

import java.math.BigDecimal;

/**
 * Dinheiro no JSON é string decimal ("4100.00"), nunca número: o JavaScript lê número como ponto
 * flutuante e perde centavos. Os DTOs recebem e devolvem String e convertem por aqui.
 */
public final class ValorMonetario {

    /** Até 10 dígitos antes do ponto e 2 depois, como no NUMERIC(12,2). */
    public static final String PADRAO_SEM_SINAL = "\\d{1,10}(\\.\\d{1,2})?";

    /** O {@link #PADRAO_SEM_SINAL}, aceitando negativo. */
    public static final String PADRAO = "-?" + PADRAO_SEM_SINAL;

    public static final String MENSAGEM = "Use um valor decimal com ponto e até 2 casas, como \"4100.00\".";

    private ValorMonetario() {}

    /** Só chamado depois da validação do DTO: o texto já segue o {@link #PADRAO}. */
    public static BigDecimal ler(String valor) {
        return new BigDecimal(valor);
    }

    public static String escrever(BigDecimal valor) {
        return valor == null ? null : valor.setScale(2).toPlainString();
    }
}
