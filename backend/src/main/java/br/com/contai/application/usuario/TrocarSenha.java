package br.com.contai.application.usuario;

import br.com.contai.application.shared.CurrentUser;
import br.com.contai.domain.shared.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.RegraDeNegocioException;
import br.com.contai.domain.usuario.RegrasSenha;
import br.com.contai.domain.usuario.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;

/**
 * Troca a senha do usuário logado (ADR 0018): confere a atual, valida a nova, desmarca a senha
 * temporária, incrementa a versaoToken, revoga todos os refresh tokens e abre uma sessão nova.
 * Senha atual errada conta no mesmo travamento do login: uma sessão roubada não pode servir para
 * adivinhar a senha e tomar a conta.
 *
 * <p>Ao virar @Service com @Transactional, use noRollbackFor = SenhaAtualIncorretaException.class.
 */
public class TrocarSenha {

    private final UsuarioRepository usuarioRepository;
    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final CodificadorSenha codificadorSenha;
    private final AbridorDeSessao abridorDeSessao;
    private final CurrentUser currentUser;
    private final Clock clock;

    public TrocarSenha(
            UsuarioRepository usuarioRepository,
            TokenRenovacaoRepository tokenRenovacaoRepository,
            CodificadorSenha codificadorSenha,
            AbridorDeSessao abridorDeSessao,
            CurrentUser currentUser,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRenovacaoRepository = tokenRenovacaoRepository;
        this.codificadorSenha = codificadorSenha;
        this.abridorDeSessao = abridorDeSessao;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    public Sessao executar(String senhaAtual, String novaSenha) {
        RegrasSenha.validar(novaSenha);
        if (novaSenha.equals(senhaAtual)) {
            throw new RegraDeNegocioException("A nova senha precisa ser diferente da atual.");
        }

        Usuario usuario = usuarioRepository
                .buscarPorId(currentUser.id())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário não encontrado."));

        if (usuario.estaTravado(clock)) {
            throw new RegraDeNegocioException("Muitas tentativas erradas. Tente novamente em alguns minutos.");
        }

        if (!codificadorSenha.confere(senhaAtual, usuario.getHashSenha())) {
            usuario.registrarFalhaLogin(clock);
            usuarioRepository.salvar(usuario);
            throw new SenhaAtualIncorretaException();
        }

        usuario.trocarSenha(codificadorSenha.codificar(novaSenha));
        usuario.registrarLoginComSucesso();
        tokenRenovacaoRepository.revogarTodosDoUsuario(usuario.getId(), Instant.now(clock));
        usuarioRepository.salvar(usuario);

        return abridorDeSessao.abrir(usuario);
    }
}
