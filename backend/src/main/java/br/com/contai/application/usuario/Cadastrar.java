package br.com.contai.application.usuario;

import br.com.contai.domain.shared.RegraDeNegocioException;
import br.com.contai.domain.usuario.RegrasSenha;
import br.com.contai.domain.usuario.Usuario;
import br.com.contai.domain.usuario.UsuarioRepository;
import java.time.Clock;

public class Cadastrar {

    private final UsuarioRepository usuarioRepository;
    private final CodificadorSenha codificadorSenha;
    private final Clock clock;

    public Cadastrar(UsuarioRepository usuarioRepository, CodificadorSenha codificadorSenha, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.codificadorSenha = codificadorSenha;
        this.clock = clock;
    }

    public UsuarioView executar(String nome, String email, String senha) {
        RegrasSenha.validar(senha);

        String emailNormalizado = Usuario.normalizarEmail(email);
        if (usuarioRepository.existePorEmail(emailNormalizado)) {
            throw new RegraDeNegocioException("Já existe uma conta com este e-mail.");
        }

        String hash = codificadorSenha.codificar(senha);
        Usuario usuario = Usuario.cadastrar(nome.trim(), emailNormalizado, hash, clock);
        usuarioRepository.salvar(usuario);
        return UsuarioView.de(usuario);
    }
}
