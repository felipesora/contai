package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.exception.AcessoBloqueadoException;
import br.com.contai.application.usuario.exception.CredenciaisInvalidasException;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login com e-mail e senha (ADR 0018). Todo caminho confere a senha exatamente uma vez, para o
 * tempo de resposta não revelar se a conta existe ou está travada; e todo erro de credencial tem a
 * mesma mensagem. BLOQUEADO só é revelado a quem acertou a senha.
 *
 * <p>Ao virar @Service com @Transactional, use noRollbackFor = CredenciaisInvalidasException.class:
 * a tentativa falha é salva antes da exceção e não pode ser desfeita, senão o travamento nunca dispara.
 */
@Service
@Transactional(noRollbackFor = CredenciaisInvalidasException.class)
public class EntrarUseCase {

    private final UsuarioRepository usuarioRepository;
    private final CodificadorSenha codificadorSenha;
    private final AbridorDeSessao abridorDeSessao;
    private final Clock clock;

    private final String hashFalso;

    public EntrarUseCase(
            UsuarioRepository usuarioRepository,
            CodificadorSenha codificadorSenha,
            AbridorDeSessao abridorDeSessao,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.codificadorSenha = codificadorSenha;
        this.abridorDeSessao = abridorDeSessao;
        this.clock = clock;
        this.hashFalso = codificadorSenha.codificar("hash-falso-para-tempo-constante");
    }

    public SessaoDto executar(String email, String senha) {
        Optional<Usuario> encontrado = usuarioRepository.buscarPorEmail(Usuario.normalizarEmail(email));
        if (encontrado.isEmpty()) {
            codificadorSenha.confere(senha, hashFalso); // gasta o mesmo tempo de um login real
            throw new CredenciaisInvalidasException();
        }

        Usuario usuario = encontrado.get();
        // Confere antes de olhar o travamento: o caminho travado também gasta o tempo do BCrypt.
        boolean senhaConfere = codificadorSenha.confere(senha, usuario.getHashSenha());

        if (usuario.estaTravado(clock)) {
            throw new CredenciaisInvalidasException();
        }

        if (!senhaConfere) {
            usuario.registrarFalhaLogin(clock);
            usuarioRepository.salvar(usuario);
            throw new CredenciaisInvalidasException();
        }

        // Só depois da senha certa: quem não sabe a senha não descobre que a conta está bloqueada.
        if (usuario.getSituacao() == Situacao.BLOQUEADO) {
            throw new AcessoBloqueadoException();
        }

        usuario.registrarLoginComSucesso();
        usuarioRepository.salvar(usuario);
        return abridorDeSessao.abrir(usuario);
    }
}
