package br.com.contai.infra.categoria.persistence;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Espelho da tabela categoria; as regras ficam na Categoria do domínio. */
@Entity
@Table(name = "categoria")
public class CategoriaEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(nullable = false)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCategoria tipo;

    @Column(nullable = false)
    private boolean arquivada;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected CategoriaEntity() {}

    static CategoriaEntity de(Categoria categoria) {
        CategoriaEntity e = new CategoriaEntity();
        e.id = categoria.getId();
        e.userId = categoria.getUserId();
        e.nome = categoria.getNome();
        e.tipo = categoria.getTipo();
        e.arquivada = categoria.isArquivada();
        e.criadoEm = categoria.getCriadoEm();
        return e;
    }

    Categoria paraDominio() {
        return Categoria.reconstituir(id, userId, nome, tipo, arquivada, criadoEm);
    }
}
