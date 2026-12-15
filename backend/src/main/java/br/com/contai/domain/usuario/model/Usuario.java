package br.com.contai.domain.usuario.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

public class Usuario {

    private static final int MAX_TENTATIVAS = 5;
    private static final Duration DURACAO_TRAVAMENTO = Duration.ofMinutes(15);

    private UUID id;
    private String email;
    private String nome;
    private String hashSenha;
    private boolean senhaTemporaria;
    private int tentativasFalhas;
    private Instant bloqueadoAte;
    private Papel papel;
    private Situacao situacao;
    private int versaoToken;
    private Instant aprovadoEm;
    private UUID aprovadoPor;
    private Instant criadoEm;

    private Usuario() {}

    public static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static Usuario cadastrar(String nome, String email, String hashSenha, Clock clock) {
        Usuario u = new Usuario();
        u.id = UUID.randomUUID();
        u.nome = nome;
        u.email = normalizarEmail(email);
        u.hashSenha = hashSenha;
        u.papel = Papel.USUARIO;
        u.situacao = Situacao.PENDENTE;
        u.criadoEm = Instant.now(clock);
        return u;
    }

    public static Usuario criarAdminInicial(String email, String hashSenha, Clock clock) {
        Instant agora = Instant.now(clock);
        Usuario u = new Usuario();
        u.id = UUID.randomUUID();
        u.nome = "Administrador";
        u.email = normalizarEmail(email);
        u.hashSenha = hashSenha;
        u.senhaTemporaria = true;
        u.papel = Papel.ADMIN;
        u.situacao = Situacao.APROVADO;
        u.aprovadoEm = agora;
        u.criadoEm = agora;
        return u;
    }

    public static Usuario reconstituir(
            UUID id,
            String email,
            String nome,
            String hashSenha,
            boolean senhaTemporaria,
            int tentativasFalhas,
            Instant bloqueadoAte,
            Papel papel,
            Situacao situacao,
            int versaoToken,
            Instant aprovadoEm,
            UUID aprovadoPor,
            Instant criadoEm) {
        Usuario u = new Usuario();
        u.id = id;
        u.email = email;
        u.nome = nome;
        u.hashSenha = hashSenha;
        u.senhaTemporaria = senhaTemporaria;
        u.tentativasFalhas = tentativasFalhas;
        u.bloqueadoAte = bloqueadoAte;
        u.papel = papel;
        u.situacao = situacao;
        u.versaoToken = versaoToken;
        u.aprovadoEm = aprovadoEm;
        u.aprovadoPor = aprovadoPor;
        u.criadoEm = criadoEm;
        return u;
    }

    public void aprovar(UUID idAdmin, Clock clock) {
        if (situacao != Situacao.PENDENTE) {
            throw new RegraDeNegocioException("Só é possível aprovar um usuário pendente.");
        }
        this.situacao = Situacao.APROVADO;
        this.aprovadoPor = idAdmin;
        this.aprovadoEm = Instant.now(clock);
    }

    public void recusar(UUID idAdmin) {
        if (situacao != Situacao.PENDENTE) {
            throw new RegraDeNegocioException("Só é possível recusar um usuário pendente.");
        }
        if (idAdmin.equals(this.id)) {
            throw new RegraDeNegocioException("O administrador não pode recusar a si mesmo.");
        }
        this.situacao = Situacao.RECUSADO;
    }

    public void solicitarAcessoNovamente() {
        if (situacao != Situacao.RECUSADO) {
            throw new RegraDeNegocioException("Só um usuário recusado pode solicitar acesso novamente.");
        }
        this.situacao = Situacao.PENDENTE;
    }

    public void bloquear(UUID idAdmin) {
        if (situacao == Situacao.BLOQUEADO) {
            throw new RegraDeNegocioException("Usuário já bloqueado.");
        }
        if (idAdmin.equals(this.id)) {
            throw new RegraDeNegocioException("O administrador não pode bloquear a si mesmo.");
        }
        this.situacao = Situacao.BLOQUEADO;
        incrementarVersaoToken();
    }

    public void desbloquear() {
        if (situacao != Situacao.BLOQUEADO) {
            throw new RegraDeNegocioException("Só é possível desbloquear um usuário bloqueado.");
        }
        this.situacao = (aprovadoEm != null) ? Situacao.APROVADO : Situacao.PENDENTE;
    }

    public void promoverAAdmin() {
        if (papel == Papel.ADMIN) {
            throw new RegraDeNegocioException("Usuário já é administrador.");
        }
        if (situacao != Situacao.APROVADO) {
            throw new RegraDeNegocioException("Só é possível promover um usuário aprovado.");
        }
        this.papel = Papel.ADMIN;
    }

    public boolean estaTravado(Clock clock) {
        if (bloqueadoAte == null) {
            return false;
        }
        Instant agora = Instant.now(clock);
        return agora.isBefore(bloqueadoAte);
    }

    public void registrarFalhaLogin(Clock clock) {
        if (bloqueadoAte != null && !estaTravado(clock)) {
            zerarTravamento();
        }

        if (estaTravado(clock)) {
            return;
        }

        tentativasFalhas++;
        if (tentativasFalhas >= MAX_TENTATIVAS) {
            Instant agora = Instant.now(clock);
            bloqueadoAte = agora.plus(DURACAO_TRAVAMENTO);
        }
    }

    public void registrarLoginComSucesso() {
        zerarTravamento();
    }

    public void liberarLogin() {
        zerarTravamento();
    }

    public void trocarSenha(String novoHash) {
        this.hashSenha = novoHash;
        this.senhaTemporaria = false;
        incrementarVersaoToken();
    }

    public void definirSenhaTemporaria(String hash, UUID idAdmin) {
        if (idAdmin.equals(this.id)) {
            throw new RegraDeNegocioException("O administrador não pode gerar senha temporária para si mesmo.");
        }
        this.hashSenha = hash;
        this.senhaTemporaria = true;
        incrementarVersaoToken();
        zerarTravamento();
    }

    private void incrementarVersaoToken() {
        this.versaoToken++;
    }

    private void zerarTravamento() {
        this.tentativasFalhas = 0;
        this.bloqueadoAte = null;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNome() {
        return nome;
    }

    public String getHashSenha() {
        return hashSenha;
    }

    public boolean isSenhaTemporaria() {
        return senhaTemporaria;
    }

    public int getTentativasFalhas() {
        return tentativasFalhas;
    }

    public Instant getBloqueadoAte() {
        return bloqueadoAte;
    }

    public Papel getPapel() {
        return papel;
    }

    public Situacao getSituacao() {
        return situacao;
    }

    public int getVersaoToken() {
        return versaoToken;
    }

    public Instant getAprovadoEm() {
        return aprovadoEm;
    }

    public UUID getAprovadoPor() {
        return aprovadoPor;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
