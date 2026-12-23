package br.com.contai.domain.investimento.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Quanto a pessoa disse que o produto valia num dia, já sem imposto (ADR 0030). Só existe um por produto e dia.
 *
 * @param contaId o produto, que é uma conta do tipo INVESTIMENTO
 */
public record ValorInformado(
        UUID id, UUID userId, UUID contaId, BigDecimal valor, LocalDate data, Instant informadoEm) {

    public static ValorInformado novo(UUID userId, UUID contaId, BigDecimal valor, LocalDate data, Clock clock) {
        return new ValorInformado(UUID.randomUUID(), userId, contaId, validar(valor), data, Instant.now(clock));
    }

    /** Informado de novo no mesmo dia: o que foi registrado até agora já está neste valor. */
    public ValorInformado informarDeNovo(BigDecimal novoValor, Clock clock) {
        return new ValorInformado(id, userId, contaId, validar(novoValor), data, Instant.now(clock));
    }

    /** Correção: mantém quando foi informado, para a ordem no dia não mudar. */
    public ValorInformado editar(BigDecimal novoValor, LocalDate novaData) {
        return new ValorInformado(id, userId, contaId, validar(novoValor), novaData, informadoEm);
    }

    /** Pode ser zero: o produto que perdeu tudo. */
    private static BigDecimal validar(BigDecimal valor) {
        BigDecimal emCentavos = Dinheiro.validar(valor);
        if (emCentavos.signum() < 0) {
            throw new RegraDeNegocioException("O valor do produto não pode ser negativo.");
        }
        return emCentavos;
    }
}
