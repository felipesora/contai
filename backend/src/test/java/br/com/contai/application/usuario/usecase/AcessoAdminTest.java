package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Testes unitários do AcessoAdmin: quem não é ADMIN aprovado recebe 404. */
class AcessoAdminTest {

    private final CenarioAdmin cenario = new CenarioAdmin();

    @Test
    void adminAprovadoPassaERecebeOProprioId() {
        assertThat(cenario.comoAdmin().exigirAdmin()).isEqualTo(cenario.admin.getId());
    }

    @Test
    void usuarioComumRecebe404() {
        AcessoAdmin acesso = cenario.comoUsuarioComum();

        assertThatThrownBy(acesso::exigirAdmin)
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Usuário não encontrado.");
    }

    @Test
    void adminBloqueadoRecebe404() {
        Usuario outroAdmin = Usuario.criarAdminInicial("outro@contai.com", "hash", cenario.relogio);
        outroAdmin.bloquear(cenario.admin.getId());
        cenario.usuarios.salvar(outroAdmin);

        AcessoAdmin acesso = new AcessoAdmin(cenario.usuarios, outroAdmin::getId);

        assertThatThrownBy(acesso::exigirAdmin).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void usuarioLogadoInexistenteRecebe404() {
        AcessoAdmin acesso = new AcessoAdmin(cenario.usuarios, UUID::randomUUID);

        assertThatThrownBy(acesso::exigirAdmin).isInstanceOf(RecursoNaoEncontradoException.class);
    }

    @Test
    void buscarUsuarioDevolveOAlvo() {
        Usuario alvo = cenario.usuarioEm(Situacao.PENDENTE);

        assertThat(cenario.comoAdmin().buscarUsuario(alvo.getId()).getEmail()).isEqualTo(alvo.getEmail());
    }

    /** De fora, "não é admin" e "usuário não existe" são indistinguíveis. */
    @Test
    void alvoInexistenteRecebe404ComAMesmaMensagem() {
        assertThatThrownBy(() -> cenario.comoAdmin().buscarUsuario(UUID.randomUUID()))
                .isInstanceOf(RecursoNaoEncontradoException.class)
                .hasMessage("Usuário não encontrado.");
    }
}
