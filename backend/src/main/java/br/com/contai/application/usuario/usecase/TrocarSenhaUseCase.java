package br.com.contai.application.usuario.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.exception.SenhaAtualIncorretaException;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.RegrasSenha;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca a senha do usuário logado (ADR 0018): confere a atual, valida a nova, desmarca a senha
 * temporária, incrementa a versaoToken, revoga todos os refresh tokens e abre uma sessão nova.
 * Senha atual errada conta no mesmo travamento do login: uma sessão roubada não pode servir para
 * adivinhar a senha e tomar a conta.
 *
 * <p>Ao virar @Service com @Transactional, use noRollbackFor = SenhaAtualIncorretaException.class.
 */
@Service
@Transactional(noRollbackFor = SenhaAtualIncorretaException.class)
public class TrocarSenhaUseCase {

    private final UsuarioRepository usuarioRepository;
    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final CodificadorSenha codificadorSenha;
    private final AbridorDeSessao abridorDeSessao;
    private final CurrentUser currentUser;
    private final Clock clock;

    public TrocarSenhaUseCase(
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

    public SessaoDto executar(String senhaAtual, String novaSenha) {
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
