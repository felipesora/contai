package br.com.contai.infra.usuario.persistence;

import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Espelho da tabela usuario. Sem regra de negócio: as regras ficam no Usuario do domínio, e esta classe
 * só converte de e para ele.
 */
@Entity
@Table(name = "usuario")
public class UsuarioEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String nome;

    @Column(name = "hash_senha", nullable = false)
    private String hashSenha;

    @Column(name = "senha_temporaria", nullable = false)
    private boolean senhaTemporaria;

    @Column(name = "tentativas_falhas", nullable = false)
    private int tentativasFalhas;

    @Column(name = "bloqueado_ate")
    private Instant bloqueadoAte;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Papel papel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Situacao situacao;

    @Column(name = "versao_token", nullable = false)
    private int versaoToken;

    @Column(name = "aprovado_em")
    private Instant aprovadoEm;

    @Column(name = "aprovado_por")
    private UUID aprovadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** Só para o Hibernate. */
    protected UsuarioEntity() {}

    static UsuarioEntity de(Usuario usuario) {
        UsuarioEntity e = new UsuarioEntity();
        e.id = usuario.getId();
        e.email = usuario.getEmail();
        e.nome = usuario.getNome();
        e.hashSenha = usuario.getHashSenha();
        e.senhaTemporaria = usuario.isSenhaTemporaria();
        e.tentativasFalhas = usuario.getTentativasFalhas();
        e.bloqueadoAte = usuario.getBloqueadoAte();
        e.papel = usuario.getPapel();
        e.situacao = usuario.getSituacao();
        e.versaoToken = usuario.getVersaoToken();
        e.aprovadoEm = usuario.getAprovadoEm();
        e.aprovadoPor = usuario.getAprovadoPor();
        e.criadoEm = usuario.getCriadoEm();
        return e;
    }

    Usuario paraDominio() {
        return Usuario.reconstituir(
                id,
                email,
                nome,
                hashSenha,
                senhaTemporaria,
                tentativasFalhas,
                bloqueadoAte,
                papel,
                situacao,
                versaoToken,
                aprovadoEm,
                aprovadoPor,
                criadoEm);
    }
}
