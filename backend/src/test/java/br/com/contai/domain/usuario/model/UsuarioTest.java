package br.com.contai.domain.usuario.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Testes unitários do Usuario: Java puro, sem Spring e sem banco. */
class UsuarioTest {

    // Relógio parado: Instant.now(clock) sempre devolve este instante.
    private static final Instant AGORA = Instant.parse("2026-12-10T12:00:00Z");
    private final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);

    private final UUID idAdmin = UUID.randomUUID();

    private Usuario novoUsuario() {
        return Usuario.cadastrar("Ana", "ana@email.com", "hash", clock);
    }

    /** Leva um usuário recém-cadastrado até a situação pedida, pelas transições válidas. */
    private Usuario usuarioEm(Situacao situacao) {
        Usuario u = novoUsuario();
        switch (situacao) {
            case PENDENTE -> {}
            case APROVADO -> u.aprovar(idAdmin, clock);
            case RECUSADO -> u.recusar(idAdmin);
            case BLOQUEADO -> u.bloquear(idAdmin);
        }
        return u;
    }

    @Nested
    class Cadastrar {

        @Test
        void nascePendenteComPapelUsuario() {
            Usuario u = novoUsuario();

            assertThat(u.getSituacao()).isEqualTo(Situacao.PENDENTE);
            assertThat(u.getPapel()).isEqualTo(Papel.USUARIO);
        }

        @Test
        void guardaEmailEmMinusculasESemEspacos() {
            Usuario u = Usuario.cadastrar("Ana", "  Ana@Email.COM ", "hash", clock);

            assertThat(u.getEmail()).isEqualTo("ana@email.com");
        }

        @Test
        void preencheIdCriadoEmEDadosInformados() {
            Usuario u = novoUsuario();

            assertThat(u.getId()).isNotNull();
            assertThat(u.getCriadoEm()).isEqualTo(AGORA);
            assertThat(u.getNome()).isEqualTo("Ana");
            assertThat(u.getHashSenha()).isEqualTo("hash");
        }

        @Test
        void comecaSemTravamentoSemSenhaTemporariaENaVersaoZero() {
            Usuario u = novoUsuario();

            assertThat(u.getTentativasFalhas()).isZero();
            assertThat(u.getBloqueadoAte()).isNull();
            assertThat(u.isSenhaTemporaria()).isFalse();
            assertThat(u.getVersaoToken()).isZero();
        }
    }

    @Nested
    class CriarAdminInicial {

        private Usuario admin() {
            return Usuario.criarAdminInicial(" Admin@Contai.com ", "hash", clock);
        }

        @Test
        void nasceAdminAprovadoComSenhaTemporaria() {
            Usuario u = admin();

            assertThat(u.getPapel()).isEqualTo(Papel.ADMIN);
            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);
            assertThat(u.isSenhaTemporaria()).isTrue();
        }

        @Test
        void guardaEmailEmMinusculasESemEspacos() {
            assertThat(admin().getEmail()).isEqualTo("admin@contai.com");
        }

        @Test
        void preencheIdNomeHashECriadoEm() {
            Usuario u = admin();

            assertThat(u.getId()).isNotNull();
            assertThat(u.getNome()).isEqualTo("Administrador");
            assertThat(u.getHashSenha()).isEqualTo("hash");
            assertThat(u.getCriadoEm()).isEqualTo(AGORA);
        }

        @Test
        void nasceComAprovadoEmPreenchidoESemAprovadoPor() {
            Usuario u = admin();

            assertThat(u.getAprovadoEm()).isEqualTo(AGORA);
            assertThat(u.getAprovadoPor()).isNull();
        }

        @Test
        void comecaSemTravamentoENaVersaoZero() {
            Usuario u = admin();

            assertThat(u.getTentativasFalhas()).isZero();
            assertThat(u.getBloqueadoAte()).isNull();
            assertThat(u.getVersaoToken()).isZero();
        }

        @Test
        void desbloqueadoVoltaParaAprovado() {
            Usuario u = admin();
            u.bloquear(UUID.randomUUID()); // outro admin

            u.desbloquear();

            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);
        }
    }

    @Nested
    class Reconstituir {

        // Valores todos diferentes entre si: se dois parâmetros do mesmo tipo forem trocados
        // dentro do reconstituir (ex.: aprovadoEm e criadoEm), o teste percebe.
        private final UUID id = UUID.randomUUID();
        private final UUID aprovador = UUID.randomUUID();
        private final Instant criadoEm = AGORA.minus(Duration.ofDays(30));
        private final Instant aprovadoEm = AGORA.minus(Duration.ofDays(29));
        private final Instant bloqueadoAte = AGORA.plus(Duration.ofMinutes(10));

        /** Um ADMIN aprovado, travado e com senha temporária: um estado impossível de montar pelo cadastrar. */
        private Usuario adminReconstituido() {
            return Usuario.reconstituir(
                    id,
                    "admin@email.com",
                    "Admin",
                    "hash-admin",
                    true,
                    5,
                    bloqueadoAte,
                    Papel.ADMIN,
                    Situacao.APROVADO,
                    7,
                    aprovadoEm,
                    aprovador,
                    criadoEm);
        }

        @Test
        void copiaCadaCampoParaOGetterCerto() {
            Usuario u = adminReconstituido();

            assertThat(u.getId()).isEqualTo(id);
            assertThat(u.getEmail()).isEqualTo("admin@email.com");
            assertThat(u.getNome()).isEqualTo("Admin");
            assertThat(u.getHashSenha()).isEqualTo("hash-admin");
            assertThat(u.isSenhaTemporaria()).isTrue();
            assertThat(u.getTentativasFalhas()).isEqualTo(5);
            assertThat(u.getBloqueadoAte()).isEqualTo(bloqueadoAte);
            assertThat(u.getPapel()).isEqualTo(Papel.ADMIN);
            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);
            assertThat(u.getVersaoToken()).isEqualTo(7);
            assertThat(u.getAprovadoEm()).isEqualTo(aprovadoEm);
            assertThat(u.getAprovadoPor()).isEqualTo(aprovador);
            assertThat(u.getCriadoEm()).isEqualTo(criadoEm);
        }

        @Test
        void aceitaCamposOpcionaisNulos() {
            // Um usuário pendente vindo do banco: nunca aprovado e nunca travado.
            Usuario u = Usuario.reconstituir(
                    id,
                    "ana@email.com",
                    "Ana",
                    "hash",
                    false,
                    0,
                    null,
                    Papel.USUARIO,
                    Situacao.PENDENTE,
                    0,
                    null,
                    null,
                    criadoEm);

            assertThat(u.getBloqueadoAte()).isNull();
            assertThat(u.getAprovadoEm()).isNull();
            assertThat(u.getAprovadoPor()).isNull();
        }

        @Test
        void asRegrasContinuamValendoDepoisDeReconstituir() {
            Usuario u = adminReconstituido();

            // Travado até AGORA + 10 min, como veio do banco
            assertThat(u.estaTravado(clock)).isTrue();

            // Aprovado antes: bloquear e desbloquear volta para APROVADO
            u.bloquear(idAdmin);
            assertThat(u.getVersaoToken()).isEqualTo(8);
            u.desbloquear();
            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);

            // Transição fora da tabela continua proibida
            assertThatThrownBy(() -> u.aprovar(idAdmin, clock)).isInstanceOf(RegraDeNegocioException.class);
        }
    }

    @Nested
    class Aprovar {

        @Test
        void pendenteViraAprovadoERegistraQuemEQuando() {
            Usuario u = usuarioEm(Situacao.PENDENTE);

            u.aprovar(idAdmin, clock);

            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);
            assertThat(u.getAprovadoPor()).isEqualTo(idAdmin);
            assertThat(u.getAprovadoEm()).isEqualTo(AGORA);
        }

        // Roda uma vez para cada situação, exceto PENDENTE.
        @ParameterizedTest
        @EnumSource(value = Situacao.class, names = "PENDENTE", mode = EnumSource.Mode.EXCLUDE)
        void foraDePendenteLancaExcecao(Situacao situacao) {
            Usuario u = usuarioEm(situacao);

            assertThatThrownBy(() -> u.aprovar(idAdmin, clock)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(u.getSituacao()).isEqualTo(situacao);
        }
    }

    @Nested
    class Recusar {

        @Test
        void pendenteViraRecusado() {
            Usuario u = usuarioEm(Situacao.PENDENTE);

            u.recusar(idAdmin);

            assertThat(u.getSituacao()).isEqualTo(Situacao.RECUSADO);
        }

        @ParameterizedTest
        @EnumSource(value = Situacao.class, names = "PENDENTE", mode = EnumSource.Mode.EXCLUDE)
        void foraDePendenteLancaExcecao(Situacao situacao) {
            Usuario u = usuarioEm(situacao);

            assertThatThrownBy(() -> u.recusar(idAdmin)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(u.getSituacao()).isEqualTo(situacao);
        }

        @Test
        void naoPodeRecusarASiMesmo() {
            Usuario u = usuarioEm(Situacao.PENDENTE);

            assertThatThrownBy(() -> u.recusar(u.getId()))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("si mesmo");
            assertThat(u.getSituacao()).isEqualTo(Situacao.PENDENTE);
        }
    }

    @Nested
    class SolicitarAcessoNovamente {

        @Test
        void recusadoVoltaParaPendente() {
            Usuario u = usuarioEm(Situacao.RECUSADO);

            u.solicitarAcessoNovamente();

            assertThat(u.getSituacao()).isEqualTo(Situacao.PENDENTE);
        }

        @ParameterizedTest
        @EnumSource(value = Situacao.class, names = "RECUSADO", mode = EnumSource.Mode.EXCLUDE)
        void foraDeRecusadoLancaExcecao(Situacao situacao) {
            Usuario u = usuarioEm(situacao);

            assertThatThrownBy(u::solicitarAcessoNovamente).isInstanceOf(RegraDeNegocioException.class);
            assertThat(u.getSituacao()).isEqualTo(situacao);
        }
    }

    @Nested
    class Bloquear {

        @ParameterizedTest
        @EnumSource(
                value = Situacao.class,
                names = {"PENDENTE", "APROVADO", "RECUSADO"})
        void pendenteAprovadoOuRecusadoViraBloqueado(Situacao situacao) {
            Usuario u = usuarioEm(situacao);

            u.bloquear(idAdmin);

            assertThat(u.getSituacao()).isEqualTo(Situacao.BLOQUEADO);
        }

        @Test
        void incrementaVersaoTokenParaDerrubarSessoes() {
            Usuario u = usuarioEm(Situacao.APROVADO);
            int versaoAntes = u.getVersaoToken();

            u.bloquear(idAdmin);

            assertThat(u.getVersaoToken()).isEqualTo(versaoAntes + 1);
        }

        @Test
        void jaBloqueadoLancaExcecaoSemIncrementarVersao() {
            Usuario u = usuarioEm(Situacao.BLOQUEADO);
            int versaoAntes = u.getVersaoToken();

            assertThatThrownBy(() -> u.bloquear(idAdmin)).isInstanceOf(RegraDeNegocioException.class);
            assertThat(u.getVersaoToken()).isEqualTo(versaoAntes);
        }

        @Test
        void naoPodeBloquearASiMesmo() {
            Usuario u = usuarioEm(Situacao.APROVADO);

            assertThatThrownBy(() -> u.bloquear(u.getId()))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("si mesmo");
            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);
            assertThat(u.getVersaoToken()).isZero();
        }
    }

    @Nested
    class PromoverAAdmin {

        @Test
        void aprovadoViraAdminSemMudarASituacao() {
            Usuario u = usuarioEm(Situacao.APROVADO);

            u.promoverAAdmin();

            assertThat(u.getPapel()).isEqualTo(Papel.ADMIN);
            assertThat(u.getSituacao()).isEqualTo(Situacao.APROVADO);
        }

        // O papel é lido do banco a cada requisição: a sessão aberta continua valendo e já vê o novo papel.
        @Test
        void naoIncrementaVersaoTokenParaNaoDerrubarASessao() {
            Usuario u = usuarioEm(Situacao.APROVADO);

            u.promoverAAdmin();

            assertThat(u.getVersaoToken()).isZero();
        }

        @ParameterizedTest
        @EnumSource(value = Situacao.class, names = "APROVADO", mode = EnumSource.Mode.EXCLUDE)
        void foraDeAprovadoLancaExcecao(Situacao situacao) {
            Usuario u = usuarioEm(situacao);

            assertThatThrownBy(u::promoverAAdmin)
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("aprovado");
            assertThat(u.getPapel()).isEqualTo(Papel.USUARIO);
        }

        @Test
        void jaAdminLancaExcecao() {
            Usuario admin = Usuario.criarAdminInicial("admin@email.com", "hash", clock);

            assertThatThrownBy(admin::promoverAAdmin)
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("já é administrador");
        }

        // O ADMIN inicial bloqueado mantém o papel: é isso que impede a inicialização de criar outro.
        @Test
        void bloquearUmAdminNaoTiraOPapel() {
            Usuario admin = Usuario.criarAdminInicial("admin@email.com", "hash", clock);

            admin.bloquear(idAdmin);

            assertThat(admin.getPapel()).isEqualTo(Papel.ADMIN);
        }
    }

    @Nested
    class Desbloquear {

        // Bloqueia a partir de cada situação e confere para onde o desbloqueio leva:
        // só volta a APROVADO quem já tinha sido aprovado antes do bloqueio.
        @ParameterizedTest
        @CsvSource({"APROVADO, APROVADO", "PENDENTE, PENDENTE", "RECUSADO, PENDENTE"})
        void voltaParaAprovadoSoSeJaTinhaSidoAprovado(Situacao antesDoBloqueio, Situacao depoisDoDesbloqueio) {
            Usuario u = usuarioEm(antesDoBloqueio);
            u.bloquear(idAdmin);

            u.desbloquear();

            assertThat(u.getSituacao()).isEqualTo(depoisDoDesbloqueio);
        }

        @Test
        void naoApagaQuemAprovouNemQuando() {
            Usuario u = usuarioEm(Situacao.APROVADO);
            u.bloquear(idAdmin);

            u.desbloquear();

            assertThat(u.getAprovadoPor()).isEqualTo(idAdmin);
            assertThat(u.getAprovadoEm()).isEqualTo(AGORA);
        }

        @ParameterizedTest
        @EnumSource(value = Situacao.class, names = "BLOQUEADO", mode = EnumSource.Mode.EXCLUDE)
        void foraDeBloqueadoLancaExcecao(Situacao situacao) {
            Usuario u = usuarioEm(situacao);

            assertThatThrownBy(() -> u.desbloquear()).isInstanceOf(RegraDeNegocioException.class);
            assertThat(u.getSituacao()).isEqualTo(situacao);
        }
    }

    @Nested
    class Travamento {

        /** Um relógio parado N minutos/segundos depois de AGORA: é assim que o teste "viaja no tempo". */
        private Clock depoisDe(Duration tempo) {
            return Clock.fixed(AGORA.plus(tempo), ZoneOffset.UTC);
        }

        private void errarSenha(Usuario u, int vezes, Clock relogio) {
            for (int i = 0; i < vezes; i++) {
                u.registrarFalhaLogin(relogio);
            }
        }

        @Test
        void quatroErrosNaoTravam() {
            Usuario u = novoUsuario();

            errarSenha(u, 4, clock);

            assertThat(u.estaTravado(clock)).isFalse();
            assertThat(u.getTentativasFalhas()).isEqualTo(4);
            assertThat(u.getBloqueadoAte()).isNull();
        }

        @Test
        void quintoErroTravaPorQuinzeMinutos() {
            Usuario u = novoUsuario();

            errarSenha(u, 5, clock);

            assertThat(u.estaTravado(clock)).isTrue();
            assertThat(u.getBloqueadoAte()).isEqualTo(AGORA.plus(Duration.ofMinutes(15)));
        }

        @Test
        void continuaTravadoAte14min59sEDestravaAos15min() {
            Usuario u = novoUsuario();
            errarSenha(u, 5, clock);

            assertThat(u.estaTravado(depoisDe(Duration.ofMinutes(15).minusSeconds(1))))
                    .isTrue();
            assertThat(u.estaTravado(depoisDe(Duration.ofMinutes(15)))).isFalse();
        }

        @Test
        void errarEnquantoTravadoNaoEstendeOPrazo() {
            Usuario u = novoUsuario();
            errarSenha(u, 5, clock);
            Instant prazo = u.getBloqueadoAte();

            errarSenha(u, 3, depoisDe(Duration.ofMinutes(10)));

            assertThat(u.getBloqueadoAte()).isEqualTo(prazo);
            assertThat(u.getTentativasFalhas()).isEqualTo(5);
        }

        @Test
        void erroDepoisQueOPrazoVenceuRecomecaAContagem() {
            Usuario u = novoUsuario();
            errarSenha(u, 5, clock);
            Clock vinteMinutosDepois = depoisDe(Duration.ofMinutes(20));

            u.registrarFalhaLogin(vinteMinutosDepois);

            assertThat(u.getTentativasFalhas()).isEqualTo(1);
            assertThat(u.getBloqueadoAte()).isNull();
            assertThat(u.estaTravado(vinteMinutosDepois)).isFalse();
        }

        @Test
        void loginCertoZeraAContagemPorqueSoContamErrosSeguidos() {
            Usuario u = novoUsuario();
            errarSenha(u, 3, clock);

            u.registrarLoginComSucesso();
            errarSenha(u, 3, clock);

            assertThat(u.getTentativasFalhas()).isEqualTo(3);
            assertThat(u.estaTravado(clock)).isFalse();
        }

        @Test
        void liberarLoginDestravaAntesDoPrazo() {
            Usuario u = novoUsuario();
            errarSenha(u, 5, clock);

            u.liberarLogin();

            assertThat(u.estaTravado(clock)).isFalse();
            assertThat(u.getTentativasFalhas()).isZero();
            assertThat(u.getBloqueadoAte()).isNull();
        }

        @Test
        void liberarLoginNaoMexeNaSituacao() {
            Usuario u = usuarioEm(Situacao.BLOQUEADO);
            errarSenha(u, 5, clock);

            u.liberarLogin();

            assertThat(u.getSituacao()).isEqualTo(Situacao.BLOQUEADO);
        }
    }

    @Nested
    class Senha {

        @Test
        void trocarSenhaGuardaONovoHash() {
            Usuario u = novoUsuario();

            u.trocarSenha("hash-novo");

            assertThat(u.getHashSenha()).isEqualTo("hash-novo");
        }

        @Test
        void trocarSenhaTiraASenhaTemporaria() {
            Usuario u = novoUsuario();
            u.definirSenhaTemporaria("hash-temporario", idAdmin);

            u.trocarSenha("hash-novo");

            assertThat(u.isSenhaTemporaria()).isFalse();
        }

        @Test
        void trocarSenhaIncrementaVersaoTokenParaDerrubarSessoes() {
            Usuario u = novoUsuario();
            int versaoAntes = u.getVersaoToken();

            u.trocarSenha("hash-novo");

            assertThat(u.getVersaoToken()).isEqualTo(versaoAntes + 1);
        }

        @Test
        void definirSenhaTemporariaGuardaOHashEMarcaComoTemporaria() {
            Usuario u = novoUsuario();

            u.definirSenhaTemporaria("hash-temporario", idAdmin);

            assertThat(u.getHashSenha()).isEqualTo("hash-temporario");
            assertThat(u.isSenhaTemporaria()).isTrue();
        }

        @Test
        void definirSenhaTemporariaIncrementaVersaoTokenParaDerrubarSessoes() {
            Usuario u = novoUsuario();
            int versaoAntes = u.getVersaoToken();

            u.definirSenhaTemporaria("hash-temporario", idAdmin);

            assertThat(u.getVersaoToken()).isEqualTo(versaoAntes + 1);
        }

        @Test
        void definirSenhaTemporariaDestravaOLoginParaUsarASenhaNovaNaHora() {
            Usuario u = novoUsuario();
            for (int i = 0; i < 5; i++) {
                u.registrarFalhaLogin(clock);
            }

            u.definirSenhaTemporaria("hash-temporario", idAdmin);

            assertThat(u.estaTravado(clock)).isFalse();
            assertThat(u.getTentativasFalhas()).isZero();
        }

        @Test
        void naoPodeGerarSenhaTemporariaParaSiMesmo() {
            Usuario u = novoUsuario();

            assertThatThrownBy(() -> u.definirSenhaTemporaria("hash-temporario", u.getId()))
                    .isInstanceOf(RegraDeNegocioException.class)
                    .hasMessageContaining("si mesmo");
            assertThat(u.getHashSenha()).isEqualTo("hash");
            assertThat(u.isSenhaTemporaria()).isFalse();
            assertThat(u.getVersaoToken()).isZero();
        }

        @Test
        void cadaTrocaIncrementaAVersaoDeNovo() {
            Usuario u = novoUsuario();

            u.definirSenhaTemporaria("hash-temporario", idAdmin);
            u.trocarSenha("hash-novo");

            assertThat(u.getVersaoToken()).isEqualTo(2);
        }
    }
}
