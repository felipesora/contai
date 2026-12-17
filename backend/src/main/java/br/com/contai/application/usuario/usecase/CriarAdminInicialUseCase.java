package br.com.contai.application.usuario.usecase;

import br.com.contai.application.categoria.usecase.CriadorCategoriasIniciais;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.usuario.model.RegrasSenha;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria o primeiro ADMIN na inicialização, se ainda não existe nenhum (ADR 0018). Quem lê ADMIN_EMAIL
 * e ADMIN_INITIAL_PASSWORD e chama este caso de uso é a infra. Falha com IllegalStateException,
 * impedindo a aplicação de subir, se não há ADMIN e as variáveis estão vazias ou inválidas, ou se o
 * e-mail já é de um usuário comum: essa conta nunca é promovida. As mensagens não trazem o e-mail
 * nem a senha, porque vão para o log.
 *
 * <p>O primeiro ADMIN nasce aprovado, sem passar pela aprovação, então recebe aqui a lista inicial de categorias
 * (ADR 0024).
 */
@Service
@Transactional
public class CriarAdminInicialUseCase {

    private final UsuarioRepository usuarioRepository;
    private final CodificadorSenha codificadorSenha;
    private final CriadorCategoriasIniciais criadorCategoriasIniciais;
    private final Clock clock;

    public CriarAdminInicialUseCase(
            UsuarioRepository usuarioRepository,
            CodificadorSenha codificadorSenha,
            CriadorCategoriasIniciais criadorCategoriasIniciais,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.codificadorSenha = codificadorSenha;
        this.criadorCategoriasIniciais = criadorCategoriasIniciais;
        this.clock = clock;
    }

    public void executar(String email, String senhaInicial) {
        if (usuarioRepository.existeAdmin()) {
            return; // depois do primeiro boot, as variáveis podem até ser apagadas
        }

        if (email == null || email.isBlank() || senhaInicial == null || senhaInicial.isBlank()) {
            throw new IllegalStateException(
                    "Não existe nenhum ADMIN e ADMIN_EMAIL ou ADMIN_INITIAL_PASSWORD está vazio: "
                            + "sem ADMIN, ninguém consegue aprovar cadastros.");
        }

        String emailNormalizado = Usuario.normalizarEmail(email);
        if (usuarioRepository.existePorEmail(emailNormalizado)) {
            throw new IllegalStateException(
                    "ADMIN_EMAIL pertence a um usuário que não é ADMIN. A conta não é promovida "
                            + "(alguém pode ter se cadastrado com esse e-mail); use outro ADMIN_EMAIL.");
        }

        try {
            RegrasSenha.validar(senhaInicial);
        } catch (RegraDeNegocioException e) {
            throw new IllegalStateException("ADMIN_INITIAL_PASSWORD inválida: " + e.getMessage(), e);
        }

        Usuario admin = Usuario.criarAdminInicial(emailNormalizado, codificadorSenha.codificar(senhaInicial), clock);
        usuarioRepository.salvar(admin);
        criadorCategoriasIniciais.criarPara(admin.getId());
    }
}
