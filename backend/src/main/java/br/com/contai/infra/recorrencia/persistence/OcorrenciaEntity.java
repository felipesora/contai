package br.com.contai.infra.recorrencia.persistence;

import br.com.contai.domain.recorrencia.model.Ocorrencia;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** Espelho da tabela recorrencia_ocorrencia. O mês de referência é um mês no domínio e o dia 1 no banco. */
@Entity
@Table(name = "recorrencia_ocorrencia")
public class OcorrenciaEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "recorrencia_id", nullable = false)
    private UUID recorrenciaId;

    @Column(name = "mes_referencia", nullable = false)
    private LocalDate mesReferencia;

    @Column(name = "lancamento_id")
    private UUID lancamentoId;

    @Column(name = "compra_id")
    private UUID compraId;

    @Column(nullable = false)
    private boolean pulada;

    @Column(name = "data_ajustada")
    private LocalDate dataAjustada;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected OcorrenciaEntity() {}

    static OcorrenciaEntity de(Ocorrencia ocorrencia) {
        OcorrenciaEntity e = new OcorrenciaEntity();
        e.id = ocorrencia.getId();
        e.userId = ocorrencia.getUserId();
        e.recorrenciaId = ocorrencia.getRecorrenciaId();
        e.mesReferencia = ocorrencia.getMesReferencia().atDay(1);
        e.lancamentoId = ocorrencia.getLancamentoId();
        e.compraId = ocorrencia.getCompraId();
        e.pulada = ocorrencia.isPulada();
        e.dataAjustada = ocorrencia.getDataAjustada();
        e.criadoEm = ocorrencia.getCriadoEm();
        return e;
    }

    Ocorrencia paraDominio() {
        return Ocorrencia.reconstituir(
                id,
                userId,
                recorrenciaId,
                YearMonth.from(mesReferencia),
                lancamentoId,
                compraId,
                pulada,
                dataAjustada,
                criadoEm);
    }
}
