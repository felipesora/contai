package br.com.contai.infra.cartao.persistence;

import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoRegraDeData;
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

/** Espelho da tabela cartao. A primeira fatura é um mês no domínio e o dia 1 do mês no banco. */
@Entity
@Table(name = "cartao")
public class CartaoEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String nome;

    @Column(name = "conta_id", nullable = false)
    private UUID contaId;

    private BigDecimal limite;

    @Enumerated(EnumType.STRING)
    @Column(name = "fechamento_tipo", nullable = false)
    private TipoRegraDeData fechamentoTipo;

    // Short porque a coluna é SMALLINT: com Integer, o ddl-auto=validate recusa a subida
    @Column(name = "fechamento_numero")
    private Short fechamentoNumero;

    @Enumerated(EnumType.STRING)
    @Column(name = "vencimento_tipo", nullable = false)
    private TipoRegraDeData vencimentoTipo;

    @Column(name = "vencimento_numero")
    private Short vencimentoNumero;

    @Column(name = "primeira_fatura", nullable = false)
    private LocalDate primeiraFatura;

    @Column(nullable = false)
    private boolean arquivado;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected CartaoEntity() {}

    static CartaoEntity de(Cartao cartao) {
        RegraDeData fechamento = cartao.getRegras().fechamento();
        RegraDeData vencimento = cartao.getRegras().vencimento();
        CartaoEntity e = new CartaoEntity();
        e.id = cartao.getId();
        e.userId = cartao.getUserId();
        e.nome = cartao.getNome();
        e.contaId = cartao.getContaId();
        e.limite = cartao.getLimite();
        e.fechamentoTipo = fechamento.tipo();
        e.fechamentoNumero = paraShort(fechamento.numero());
        e.vencimentoTipo = vencimento.tipo();
        e.vencimentoNumero = paraShort(vencimento.numero());
        e.primeiraFatura = cartao.getPrimeiraFatura().atDay(1);
        e.arquivado = cartao.isArquivado();
        e.criadoEm = cartao.getCriadoEm();
        return e;
    }

    Cartao paraDominio() {
        RegraDeData fechamento = new RegraDeData(fechamentoTipo, paraInteger(fechamentoNumero));
        RegraDeData vencimento = new RegraDeData(vencimentoTipo, paraInteger(vencimentoNumero));
        RegrasDoCartao regras = new RegrasDoCartao(fechamento, vencimento);
        YearMonth mes = YearMonth.from(primeiraFatura);
        return Cartao.reconstituir(id, userId, nome, contaId, limite, regras, mes, arquivado, criadoEm);
    }

    private static Short paraShort(Integer valor) {
        return valor == null ? null : valor.shortValue();
    }

    private static Integer paraInteger(Short valor) {
        return valor == null ? null : valor.intValue();
    }
}
