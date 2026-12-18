package br.com.contai.application.usuario.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.application.categoria.usecase.CriadorCategoriasIniciais;
import br.com.contai.application.support.CategoriaRepositoryEmMemoria;
import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.domain.usuario.model.Papel;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Testes unitários do CriarAdminInicialUseCase: na dúvida, a aplicação não sobe. */
class CriarAdminInicialUseCaseTest {

    private static final String EMAIL = "admin@contai.com";
    private static final String SENHA = "senha-inicial-123";

    private final RelogioAjustavel relogio = new RelogioAjustavel(Instant.parse("2026-12-10T12:00:00Z"));
    private final UsuarioRepositoryEmMemoria usuarios = new UsuarioRepositoryEmMemoria();
    private final CodificadorSenhaFalso codificador = new CodificadorSenhaFalso();
    private final CategoriaRepositoryEmMemoria categorias = new CategoriaRepositoryEmMemoria();
    private final CriarAdminInicialUseCase criar = new CriarAdminInicialUseCase(
            usuarios, codificador, new CriadorCategoriasIniciais(categorias, relogio), relogio);

    private List<Usuario> admins() {
        return usuarios.listarTodos().stream()
                .filter(u -> u.getPapel() == Papel.ADMIN)
                .toList();
    }

    @Nested
    class SemAdmin {

        @Test
        void criaAdminAprovadoComSenhaTemporaria() {
            criar.executar("  Admin@Contai.COM ", SENHA);

            assertThat(admins()).singleElement().satisfies(admin -> {
                assertThat(admin.getEmail()).isEqualTo(EMAIL);
                assertThat(admin.getSituacao()).isEqualTo(Situacao.APROVADO);
                assertThat(admin.isSenhaTemporaria()).isTrue();
                assertThat(admin.getAprovadoEm()).isNotNull();
                assertThat(admin.getHashSenha()).isEqualTo(codificador.codificar(SENHA));
            });
        }

        @Test
        void adminCriadoConsegueEntrarEVeQuePrecisaTrocarASenha() {
            criar.executar(EMAIL, SENHA);
            AbridorDeSessao abridor = new AbridorDeSessao(
                    new GeradorTokenSequencial(),
                    new TokenRenovacaoRepositoryEmMemoria(),
                    new EmissorAccessTokenFalso(),
                    relogio);
            EntrarUseCase entrar = new EntrarUseCase(usuarios, codificador, abridor, relogio);

            SessaoDto sessao = entrar.executar(EMAIL, SENHA);

            assertThat(sessao.usuario().papel()).isEqualTo(Papel.ADMIN);
            assertThat(sessao.usuario().senhaTemporaria()).isTrue();
        }

        @Test
        void rodarDuasVezesCriaUmSo() {
            criar.executar(EMAIL, SENHA);
            criar.executar(EMAIL, SENHA);

            assertThat(admins()).hasSize(1);
        }

        @Test
        void adminCriadoRecebeAListaInicialDeCategorias() {
            criar.executar(EMAIL, SENHA);

            Usuario admin = admins().getFirst();
            assertThat(categorias.listarAtivas(admin.getId())).hasSize(14);
        }

        @Test
        void rodarDuasVezesNaoRepeteAsCategorias() {
            criar.executar(EMAIL, SENHA);
            criar.executar(EMAIL, SENHA);

            assertThat(categorias.listarAtivas(admins().getFirst().getId())).hasSize(14);
        }
    }

    @Nested
    class ComAdmin {

        @Test
        void naoFazNadaMesmoComVariaveisVazias() {
            criar.executar(EMAIL, SENHA);

            criar.executar(null, null);
            criar.executar("", "");

            assertThat(admins()).hasSize(1);
        }

        @Test
        void naoCriaOutroMesmoComOutroEmail() {
            criar.executar(EMAIL, SENHA);

            criar.executar("outro-admin@contai.com", "outra-senha-456");

            assertThat(admins()).extracting(Usuario::getEmail).containsExactly(EMAIL);
            assertThat(categorias.listarAtivas(admins().getFirst().getId())).hasSize(14);
        }
    }

    @Nested
    class NaoSobe {

        // Na @CsvSource, valor sem aspas vira null e '' vira texto vazio.
        @ParameterizedTest
        @CsvSource({
            ", senha-inicial-123",
            "'', senha-inicial-123",
            "'   ', senha-inicial-123",
            "admin@contai.com, ",
            "admin@contai.com, ''",
            "admin@contai.com, '   '",
        })
        void variavelVaziaOuNula(String email, String senha) {
            assertThatThrownBy(() -> criar.executar(email, senha))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("ADMIN_EMAIL ou ADMIN_INITIAL_PASSWORD");

            assertThat(usuarios.listarTodos()).isEmpty();
            assertThat(categorias.guardadas()).isEmpty();
        }

        @Test
        void emailDeUsuarioComumNaoEhPromovido() {
            Usuario comum = Usuario.cadastrar("Alguém", EMAIL, "hash", relogio);
            usuarios.salvar(comum);

            assertThatThrownBy(() -> criar.executar(" ADMIN@contai.com ", SENHA))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("não é ADMIN");

            Usuario salvo = usuarios.buscarPorId(comum.getId()).orElseThrow();
            assertThat(salvo.getPapel()).isEqualTo(Papel.USUARIO);
            assertThat(salvo.getSituacao()).isEqualTo(Situacao.PENDENTE);
            assertThat(admins()).isEmpty();
            assertThat(categorias.guardadas()).isEmpty();
        }

        @Test
        void senhaInicialInvalida() {
            assertThatThrownBy(() -> criar.executar(EMAIL, "curta"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageStartingWith("ADMIN_INITIAL_PASSWORD inválida:");

            assertThat(usuarios.listarTodos()).isEmpty();
        }

        /** As mensagens vão para o log: nem o e-mail nem a senha podem aparecer nelas. */
        @Test
        void mensagensNaoTrazemEmailNemSenha() {
            String senhaCurta = "curta-x";
            assertThatThrownBy(() -> criar.executar(EMAIL, senhaCurta))
                    .message()
                    .doesNotContain(EMAIL)
                    .doesNotContain(senhaCurta);

            assertThatThrownBy(() -> criar.executar("", SENHA)).message().doesNotContain(SENHA);

            usuarios.salvar(Usuario.cadastrar("Alguém", EMAIL, "hash", relogio));
            assertThatThrownBy(() -> criar.executar(EMAIL, SENHA))
                    .message()
                    .doesNotContain(EMAIL)
                    .doesNotContain(SENHA);
        }
    }
}
