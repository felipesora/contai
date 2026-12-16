package br.com.contai.api.support;

import java.time.LocalDate;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Faz de conta que uma conta foi criada num dia anterior, para que um lançamento de hoje fique depois da data de
 * referência e mude o saldo. A API só cria conta com a data de hoje, e data futura é recusada (issue #110); trocar
 * o Clock da aplicação criaria outro contexto do Spring, com outro container. Não é bean, como o
 * {@link ApiFinanceira}.
 */
public class ContasNoPassado {

    private final JdbcTemplate jdbc;

    public ContasNoPassado(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Move a data de referência e o SALDO_INICIAL para {@code dia}. Só para conta recém-criada, sem outros
     * lançamentos: aí o SALDO_INICIAL é igual ao saldo informado e o estado continua coerente com a ADR 0022.
     */
    public void informadaEm(UUID contaId, LocalDate dia) {
        Integer outros = jdbc.queryForObject(
                "SELECT count(*) FROM lancamento WHERE conta_id = ? AND tipo <> 'SALDO_INICIAL'",
                Integer.class,
                contaId);
        if (outros == null || outros > 0) {
            throw new IllegalStateException("A conta " + contaId + " já tem lançamentos.");
        }
        jdbc.update("UPDATE conta SET data_referencia = ? WHERE id = ?", dia, contaId);
        jdbc.update("UPDATE lancamento SET data = ? WHERE conta_id = ? AND tipo = 'SALDO_INICIAL'", dia, contaId);
    }
}
