package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Situacao;
import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.time.Clock;
import java.util.Optional;

public class Entrar {

    private final UsuarioRepository usuarioRepository;
    private final CodificadorSenha codificadorSenha;
    private final AbridorDeSessao abridorDeSessao;
    private final Clock clock;

    private final String hashFalso;

    public Entrar(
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

    public Sessao executar(String email, String senha) {
        Optional<Usuario> encontrado = usuarioRepository.buscarPorEmail(Usuario.normalizarEmail(email));
        if (encontrado.isEmpty()) {
            codificadorSenha.confere(senha, hashFalso); // gasta o mesmo tempo de um login real
            throw new CredenciaisInvalidasException();
        }

        Usuario usuario = encontrado.get();
        boolean senhaConfere = codificadorSenha.confere(senha, usuario.getHashSenha());

        if (usuario.estaTravado(clock)) {
            throw new CredenciaisInvalidasException();
        }

        if (!senhaConfere) {
            usuario.registrarFalhaLogin(clock);
            usuarioRepository.salvar(usuario);
            throw new CredenciaisInvalidasException();
        }

        if (usuario.getSituacao() == Situacao.BLOQUEADO) {
            throw new AcessoBloqueadoException();
        }

        usuario.registrarLoginComSucesso();
        usuarioRepository.salvar(usuario);
        return abridorDeSessao.abrir(usuario);
    }
}
