package br.com.contai.application.usuario.usecase;

import br.com.contai.application.categoria.usecase.CriadorCategoriasIniciais;
import br.com.contai.application.support.CategoriaRepositoryEmMemoria;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Instant;
import java.util.UUID;

/**
 * Cenário comum dos testes dos casos de uso do ADMIN: repositórios em memória (inclusive o de categorias, que a
 * aprovação usa), um relógio, um ADMIN
 * já salvo e atalhos para criar usuários em cada situação. Cada teste cria o seu, então nada vaza
 * de um teste para outro.
 */
class CenarioAdmin {

    static final String SENHA = "senha-forte-123";

    final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-10T12:00:00Z"));
    final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    final TokenRenovacaoRepositoryEmMemoria tokens = new TokenRenovacaoRepositoryEmMemoria();
    final CodificadorSenhaFalso codificador = new CodificadorSenhaFalso();
    final GeradorTokenSequencial gerador = new GeradorTokenSequencial();
    final EmissorAccessTokenFalso emissor = new EmissorAccessTokenFalso();
    final AbridorDeSessao abridor = new AbridorDeSessao(gerador, tokens, emissor, relogio);
    final CategoriaRepositoryEmMemoria categorias = new CategoriaRepositoryEmMemoria();
    final CriadorCategoriasIniciais criadorCategorias = new CriadorCategoriasIniciais(categorias, relogio);

    final Usuario admin;

    private int contador = 0;

    CenarioAdmin() {
        admin = Usuario.criarAdminInicial("admin@contai.com", codificador.codificar(SENHA), relogio);
        usuarios.salvar(admin);
    }

    /** O ADMIN do cenário é quem está logado. */
    AcessoAdmin comoAdmin() {
        return new AcessoAdmin(usuarios, admin::getId);
    }

    /** Um usuário comum aprovado é quem está logado. */
    AcessoAdmin comoUsuarioComum() {
        Usuario comum = usuarioEm(Situacao.APROVADO);
        return new AcessoAdmin(usuarios, comum::getId);
    }

    /**
     * Usuário salvo com a SENHA, levado até a situação pedida pelas transições válidas. O BLOQUEADO
     * daqui nunca foi aprovado; para um aprovado e depois bloqueado, use aprovadoEBloqueado().
     */
    Usuario usuarioEm(Situacao situacao) {
        contador++;
        Usuario u = Usuario.cadastrar(
                "Usuário " + contador, "usuario" + contador + "@email.com", codificador.codificar(SENHA), relogio);
        switch (situacao) {
            case PENDENTE -> {}
            case APROVADO -> u.aprovar(admin.getId(), relogio);
            case RECUSADO -> u.recusar(admin.getId());
            case BLOQUEADO -> u.bloquear(admin.getId());
        }
        usuarios.salvar(u);
        return u;
    }

    Usuario aprovadoEBloqueado() {
        Usuario u = usuarioEm(Situacao.APROVADO);
        u.bloquear(admin.getId());
        usuarios.salvar(u);
        return u;
    }

    Usuario salvo(UUID id) {
        return usuarios.buscarPorId(id).orElseThrow();
    }

    Usuario salvo(Usuario u) {
        return salvo(u.getId());
    }
}
