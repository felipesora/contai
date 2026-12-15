package br.com.contai.domain.shared.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;

public final class Dinheiro {

    // NUMERIC(12,2): até 10 dígitos antes da vírgula
    private static final BigDecimal LIMITE = new BigDecimal("10000000000");

    private Dinheiro() {}

    /**
     * Devolve o valor com 2 casas. Recusa mais de 2 casas porque o Postgres arredondaria o valor em silêncio
     * ao gravar em NUMERIC(12,2).
     */
    public static BigDecimal validar(BigDecimal valor) {
        if (valor == null) {
            throw new RegraDeNegocioException("Informe o valor.");
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new RegraDeNegocioException("O valor pode ter no máximo 2 casas decimais.");
        }
        BigDecimal emCentavos = valor.setScale(2);
        if (emCentavos.abs().compareTo(LIMITE) >= 0) {
            throw new RegraDeNegocioException("Valor acima do limite permitido.");
        }
        return emCentavos;
    }
}
