package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.port.EmissorAccessToken;
import br.com.contai.application.usuario.port.GeradorTokenAleatorio;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import java.time.Clock;
import org.springframework.stereotype.Component;

/**
 * Abre uma sessão nova: refresh token numa família nova e access token com a versão atual do
 * usuário. Usado no login e na troca de senha. Quem chama já deve ter aplicado ao usuário tudo o
 * que muda a versaoToken, senão o access token nasce inválido.
 */
@Component
class AbridorDeSessao {

    private final GeradorTokenAleatorio geradorTokenAleatorio;
    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final EmissorAccessToken emissorAccessToken;
    private final Clock clock;

    public AbridorDeSessao(
            GeradorTokenAleatorio geradorTokenAleatorio,
            TokenRenovacaoRepository tokenRenovacaoRepository,
            EmissorAccessToken emissorAccessToken,
            Clock clock) {
        this.geradorTokenAleatorio = geradorTokenAleatorio;
        this.tokenRenovacaoRepository = tokenRenovacaoRepository;
        this.emissorAccessToken = emissorAccessToken;
        this.clock = clock;
    }

    public SessaoDto abrir(Usuario usuario) {
        String refreshToken = geradorTokenAleatorio.gerar();
        TokenRenovacao token =
                TokenRenovacao.emitirNoLogin(usuario.getId(), TokenRenovacao.hashDe(refreshToken), clock);
        tokenRenovacaoRepository.salvar(token);

        String accessToken = emissorAccessToken.emitir(usuario);
        return new SessaoDto(accessToken, refreshToken, UsuarioDto.de(usuario));
    }
}
