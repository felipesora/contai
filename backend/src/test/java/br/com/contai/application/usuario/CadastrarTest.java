package br.com.contai.application.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.RegraDeNegocioException;
import br.com.contai.domain.usuario.Papel;
import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/** Testes unitários do Cadastrar, com as portas simuladas em memória. */
class CadastrarTest {

    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");
    private static final String SENHA_VALIDA = "senha-forte-123";

    private final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final Cadastrar cadastrar = new Cadastrar(usuarios, new CodificadorSenhaFalso(), clock);

    @Test
    void criaUsuarioPendenteComPapelUsuario() {
        UsuarioView view = cadastrar.executar("Ana", "ana@email.com", SENHA_VALIDA);

        Usuario salvo = usuarios.buscarPorId(view.id()).orElseThrow();
        assertThat(salvo.getSituacao()).isEqualTo(Situacao.PENDENTE);
        assertThat(salvo.getPapel()).isEqualTo(Papel.USUARIO);
    }

    @Test
    void guardaOHashENuncaASenha() {
        UsuarioView view = cadastrar.executar("Ana", "ana@email.com", SENHA_VALIDA);

        Usuario salvo = usuarios.buscarPorId(view.id()).orElseThrow();
        assertThat(salvo.getHashSenha()).isEqualTo("hash:" + SENHA_VALIDA);
    }

    @Test
    void guardaEmailNormalizadoENomeSemEspacos() {
        UsuarioView view = cadastrar.executar("  Ana  ", "  Ana@Email.COM ", SENHA_VALIDA);

        assertThat(view.email()).isEqualTo("ana@email.com");
        assertThat(view.nome()).isEqualTo("Ana");
    }

    @Test
    void recusaEmailJaCadastradoMesmoComOutraGrafia() {
        cadastrar.executar("Ana", "ana@email.com", SENHA_VALIDA);

        assertThatThrownBy(() -> cadastrar.executar("Outra Ana", " ANA@email.com ", SENHA_VALIDA))
                .isInstanceOf(RegraDeNegocioException.class)
                .hasMessage("Já existe uma conta com este e-mail.");
        assertThat(usuarios.listarTodos()).hasSize(1);
    }

    @Test
    void naoSalvaNadaQuandoSenhaInvalida() {
        assertThatThrownBy(() -> cadastrar.executar("Ana", "ana@email.com", "curta"))
                .isInstanceOf(RegraDeNegocioException.class);

        assertThat(usuarios.listarTodos()).isEmpty();
    }

    @Test
    void devolveOsDadosDoUsuarioCriado() {
        UsuarioView view = cadastrar.executar("Ana", "ana@email.com", SENHA_VALIDA);

        assertThat(view.id()).isNotNull();
        assertThat(view.situacao()).isEqualTo(Situacao.PENDENTE);
        assertThat(view.senhaTemporaria()).isFalse();
        assertThat(view.criadoEm()).isEqualTo(AGORA);
    }
}
