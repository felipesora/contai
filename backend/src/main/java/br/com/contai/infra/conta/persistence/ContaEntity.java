package br.com.contai.infra.conta.persistence;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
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

/** Espelho da tabela conta; as regras ficam na Conta do domínio. */
@Entity
@Table(name = "conta")
public class ContaEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoConta tipo;

    private String instituicao;

    private String produto;

    @Column(name = "saldo_informado", nullable = false)
    private BigDecimal saldoInformado;

    @Column(name = "data_referencia", nullable = false)
    private LocalDate dataReferencia;

    @Column(nullable = false)
    private boolean arquivada;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected ContaEntity() {}

    static ContaEntity de(Conta conta) {
        ContaEntity e = new ContaEntity();
        e.id = conta.getId();
        e.userId = conta.getUserId();
        e.nome = conta.getNome();
        e.tipo = conta.getTipo();
        e.instituicao = conta.getInstituicao();
        e.produto = conta.getProduto();
        e.saldoInformado = conta.getSaldoInformado();
        e.dataReferencia = conta.getDataReferencia();
        e.arquivada = conta.isArquivada();
        e.criadoEm = conta.getCriadoEm();
        return e;
    }

    Conta paraDominio() {
        return Conta.reconstituir(
                id, userId, nome, tipo, instituicao, produto, saldoInformado, dataReferencia, arquivada, criadoEm);
    }
}
