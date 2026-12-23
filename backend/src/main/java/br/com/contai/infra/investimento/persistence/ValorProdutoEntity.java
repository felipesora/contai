package br.com.contai.infra.investimento.persistence;

import br.com.contai.domain.investimento.model.ValorInformado;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Espelho da tabela valor_produto. */
@Entity
@Table(name = "valor_produto")
public class ValorProdutoEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "conta_id", nullable = false)
    private UUID contaId;

    @Column(nullable = false)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate data;

    @Column(name = "informado_em", nullable = false)
    private Instant informadoEm;

    /** Só para o Hibernate. */
    protected ValorProdutoEntity() {}

    static ValorProdutoEntity de(ValorInformado valor) {
        ValorProdutoEntity e = new ValorProdutoEntity();
        e.id = valor.id();
        e.userId = valor.userId();
        e.contaId = valor.contaId();
        e.valor = valor.valor();
        e.data = valor.data();
        e.informadoEm = valor.informadoEm();
        return e;
    }

    ValorInformado paraDominio() {
        return new ValorInformado(id, userId, contaId, valor, data, informadoEm);
    }
}
