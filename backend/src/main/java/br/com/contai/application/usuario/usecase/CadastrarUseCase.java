package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.RegrasSenha;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastro pela tela (ADR 0018): a conta nasce PENDENTE com papel USUARIO, nunca ADMIN. O formato
 * do e-mail e o nome em branco são validados na API, antes de chegar aqui.
 */
@Service
@Transactional
public class CadastrarUseCase {

    private final UsuarioRepository usuarioRepository;
    private final CodificadorSenha codificadorSenha;
    private final Clock clock;

    public CadastrarUseCase(UsuarioRepository usuarioRepository, CodificadorSenha codificadorSenha, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.codificadorSenha = codificadorSenha;
        this.clock = clock;
    }

    public UsuarioDto executar(String nome, String email, String senha) {
        RegrasSenha.validar(senha);

        String emailNormalizado = Usuario.normalizarEmail(email);
        if (usuarioRepository.existePorEmail(emailNormalizado)) {
            throw new RegraDeNegocioException("Já existe uma conta com este e-mail.");
        }

        // Por último: o BCrypt é lento de propósito, não vale gastar com um cadastro recusado.
        String hash = codificadorSenha.codificar(senha);
        Usuario usuario = Usuario.cadastrar(nome.trim(), emailNormalizado, hash, clock);
        usuarioRepository.salvar(usuario);
        return UsuarioDto.de(usuario);
    }
}
