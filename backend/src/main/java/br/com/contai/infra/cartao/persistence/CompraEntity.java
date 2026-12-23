package br.com.contai.infra.cartao.persistence;

import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.TipoCompra;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Espelho da tabela compra. As faturas são meses no domínio e o dia 1 do mês no banco. A coluna tipo_categoria não está
 * aqui: é fixa e preenchida pelo banco.
 */
@Entity
@Table(name = "compra")
public class CompraEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "cartao_id", nullable = false)
    private UUID cartaoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCompra tipo;

    @Column(nullable = false)
    private BigDecimal valor;

    // short porque a coluna é SMALLINT: com int, o ddl-auto=validate recusa a subida
    @Column(nullable = false)
    private short parcelas;

    @Column(name = "parcelas_anteriores", nullable = false)
    private short parcelasAnteriores;

    @Column(nullable = false)
    private LocalDate data;

    private String descricao;

    @Column(name = "categoria_id")
    private UUID categoriaId;

    @Column(name = "primeira_fatura", nullable = false)
    private LocalDate primeiraFatura;

    @Column(name = "ultima_fatura", nullable = false)
    private LocalDate ultimaFatura;

    @Column(name = "fatura_escolhida", nullable = false)
    private boolean faturaEscolhida;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected CompraEntity() {}

    static CompraEntity de(Compra compra) {
        CompraEntity e = new CompraEntity();
        e.id = compra.getId();
        e.userId = compra.getUserId();
        e.cartaoId = compra.getCartaoId();
        e.tipo = compra.getTipo();
        e.valor = compra.getValor();
        e.parcelas = (short) compra.getParcelas();
        e.parcelasAnteriores = (short) compra.getParcelasAnteriores();
        e.data = compra.getData();
        e.descricao = compra.getDescricao();
        e.categoriaId = compra.getCategoriaId();
        e.primeiraFatura = compra.getPrimeiraFatura().atDay(1);
        e.ultimaFatura = compra.getUltimaFatura().atDay(1);
        e.faturaEscolhida = compra.isFaturaEscolhida();
        e.criadoEm = compra.getCriadoEm();
        return e;
    }

    Compra paraDominio() {
        return Compra.reconstituir(
                id,
                userId,
                cartaoId,
                tipo,
                valor,
                parcelas,
                parcelasAnteriores,
                data,
                descricao,
                categoriaId,
                YearMonth.from(primeiraFatura),
                faturaEscolhida,
                criadoEm);
    }
}
