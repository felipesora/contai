package br.com.contai.infra.recorrencia.persistence;

import br.com.contai.domain.recorrencia.model.Frequencia;
import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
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

/**
 * Espelho da tabela recorrencia; as regras ficam na Recorrencia do domínio. Início e fim são meses no domínio e o
 * dia 1 do mês no banco.
 */
@Entity
@Table(name = "recorrencia")
public class RecorrenciaEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "conta_id")
    private UUID contaId;

    @Column(name = "cartao_id")
    private UUID cartaoId;

    @Column(name = "categoria_id")
    private UUID categoriaId;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoMovimento tipo;

    @Column(nullable = false)
    private BigDecimal valor;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Frequencia frequencia;

    // Short porque a coluna é SMALLINT: com Integer, o ddl-auto=validate recusa a subida
    @Column(name = "mes_do_ano")
    private Short mesDoAno;

    @Enumerated(EnumType.STRING)
    @Column(name = "regra_tipo", nullable = false)
    private TipoRegraDeData regraTipo;

    @Column(name = "regra_numero")
    private Short regraNumero;

    @Column(nullable = false)
    private LocalDate inicio;

    private LocalDate fim;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected RecorrenciaEntity() {}

    static RecorrenciaEntity de(Recorrencia recorrencia) {
        RecorrenciaEntity e = new RecorrenciaEntity();
        e.id = recorrencia.getId();
        e.userId = recorrencia.getUserId();
        e.contaId = recorrencia.getContaId();
        e.cartaoId = recorrencia.getCartaoId();
        e.categoriaId = recorrencia.getCategoriaId();
        e.nome = recorrencia.getNome();
        e.tipo = recorrencia.getTipo();
        e.valor = recorrencia.getValor();
        e.frequencia = recorrencia.getFrequencia();
        e.mesDoAno = paraShort(recorrencia.getMesDoAno());
        e.regraTipo = recorrencia.getRegra().tipo();
        e.regraNumero = paraShort(recorrencia.getRegra().numero());
        e.inicio = recorrencia.getInicio().atDay(1);
        e.fim = recorrencia.getFim() == null ? null : recorrencia.getFim().atDay(1);
        e.criadoEm = recorrencia.getCriadoEm();
        return e;
    }

    Recorrencia paraDominio() {
        return Recorrencia.reconstituir(
                id,
                userId,
                contaId,
                cartaoId,
                categoriaId,
                nome,
                tipo,
                valor,
                frequencia,
                paraInteger(mesDoAno),
                new RegraDeData(regraTipo, paraInteger(regraNumero)),
                YearMonth.from(inicio),
                fim == null ? null : YearMonth.from(fim),
                criadoEm);
    }

    private static Short paraShort(Integer valor) {
        return valor == null ? null : valor.shortValue();
    }

    private static Integer paraInteger(Short valor) {
        return valor == null ? null : valor.intValue();
    }
}
