package br.com.contai.infra.lancamento.persistence;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Espelho da tabela lancamento; as regras ficam no Lancamento do domínio. conta_id e categoria_id são colunas
 * simples, sem relacionamento JPA: o domínio só guarda os ids.
 */
@Entity
@Table(name = "lancamento")
public class LancamentoEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "conta_id", nullable = false)
    private UUID contaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoLancamento tipo;

    @Column(nullable = false)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate data;

    private String descricao;

    @Column(name = "transferencia_id")
    private UUID transferenciaId;

    @Column(name = "categoria_id")
    private UUID categoriaId;

    @Column(name = "incluido_no_saldo_inicial", nullable = false)
    private boolean incluidoNoSaldoInicial;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected LancamentoEntity() {}

    static LancamentoEntity de(Lancamento lancamento) {
        LancamentoEntity e = new LancamentoEntity();
        e.id = lancamento.getId();
        e.userId = lancamento.getUserId();
        e.contaId = lancamento.getContaId();
        e.tipo = lancamento.getTipo();
        e.valor = lancamento.getValor();
        e.data = lancamento.getData();
        e.descricao = lancamento.getDescricao();
        e.transferenciaId = lancamento.getTransferenciaId();
        e.categoriaId = lancamento.getCategoriaId();
        e.incluidoNoSaldoInicial = lancamento.isIncluidoNoSaldoInicial();
        e.criadoEm = lancamento.getCriadoEm();
        return e;
    }

    Lancamento paraDominio() {
        return Lancamento.reconstituir(
                id,
                userId,
                contaId,
                tipo,
                valor,
                data,
                descricao,
                transferenciaId,
                categoriaId,
                incluidoNoSaldoInicial,
                criadoEm);
    }
}
