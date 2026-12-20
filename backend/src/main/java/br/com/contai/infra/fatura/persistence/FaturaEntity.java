package br.com.contai.infra.fatura.persistence;

import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.fatura.model.FaturaGravada;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** Espelho da tabela fatura. O mês de referência é um mês no domínio e o dia 1 no banco. */
@Entity
@Table(name = "fatura")
public class FaturaEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "cartao_id", nullable = false)
    private UUID cartaoId;

    @Column(name = "mes_referencia", nullable = false)
    private LocalDate mesReferencia;

    @Column(name = "fechamento_ajustado")
    private LocalDate fechamentoAjustado;

    @Column(name = "vencimento_ajustado")
    private LocalDate vencimentoAjustado;

    @Column(name = "lancamento_id")
    private UUID lancamentoId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected FaturaEntity() {}

    static FaturaEntity de(FaturaGravada fatura) {
        FaturaEntity e = new FaturaEntity();
        e.id = fatura.id();
        e.userId = fatura.userId();
        e.cartaoId = fatura.cartaoId();
        e.mesReferencia = fatura.mesReferencia().atDay(1);
        e.fechamentoAjustado = fatura.ajuste().fechamento();
        e.vencimentoAjustado = fatura.ajuste().vencimento();
        e.lancamentoId = fatura.lancamentoId();
        e.criadoEm = fatura.criadoEm();
        return e;
    }

    FaturaGravada paraDominio() {
        AjusteDeDatas ajuste = new AjusteDeDatas(fechamentoAjustado, vencimentoAjustado);
        YearMonth mes = YearMonth.from(mesReferencia);
        return new FaturaGravada(id, userId, cartaoId, mes, ajuste, lancamentoId, criadoEm);
    }
}
