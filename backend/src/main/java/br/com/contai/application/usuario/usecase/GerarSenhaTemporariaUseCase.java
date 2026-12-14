package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.SenhaTemporariaDto;
import br.com.contai.application.usuario.port.CodificadorSenha;
import br.com.contai.application.usuario.port.GeradorTokenAleatorio;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Esqueci minha senha" (ADR 0018): o ADMIN gera uma senha aleatória, devolvida só nesta resposta e
 * guardada só como hash. A pessoa perde o acesso na hora (versaoToken + 1 e refresh tokens revogados)
 * e, ao entrar com a temporária, só consegue trocá-la. O ADMIN não gera para si mesmo (regra no
 * domínio, 422).
 */
@Service
@Transactional
public class GerarSenhaTemporariaUseCase {

    private final UsuarioRepository usuarioRepository;
    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final AcessoAdmin acessoAdmin;
    private final CodificadorSenha codificadorSenha;
    private final GeradorTokenAleatorio geradorTokenAleatorio;
    private final Clock clock;

    public GerarSenhaTemporariaUseCase(
            UsuarioRepository usuarioRepository,
            TokenRenovacaoRepository tokenRenovacaoRepository,
            AcessoAdmin acessoAdmin,
            CodificadorSenha codificadorSenha,
            GeradorTokenAleatorio geradorTokenAleatorio,
            Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRenovacaoRepository = tokenRenovacaoRepository;
        this.acessoAdmin = acessoAdmin;
        this.codificadorSenha = codificadorSenha;
        this.geradorTokenAleatorio = geradorTokenAleatorio;
        this.clock = clock;
    }

    public SenhaTemporariaDto executar(UUID idUsuario) {
        UUID idAdmin = acessoAdmin.exigirAdmin();
        Usuario usuario = acessoAdmin.buscarUsuario(idUsuario);

        // 256 bits de SecureRandom em Base64 URL-safe: 43 caracteres, dentro das RegrasSenha
        String senhaTemporaria = geradorTokenAleatorio.gerar();
        usuario.definirSenhaTemporaria(codificadorSenha.codificar(senhaTemporaria), idAdmin); // versaoToken + 1
        tokenRenovacaoRepository.revogarTodosDoUsuario(usuario.getId(), Instant.now(clock));
        usuarioRepository.salvar(usuario);
        return new SenhaTemporariaDto(senhaTemporaria);
    }
}
