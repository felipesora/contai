package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.TokenRenovacao;
import br.com.contai.domain.usuario.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.Usuario;
import java.time.Clock;

public class AbridorDeSessao {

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

    public Sessao abrir(Usuario usuario) {
        String refreshToken = geradorTokenAleatorio.gerar();
        TokenRenovacao token =
                TokenRenovacao.emitirNoLogin(usuario.getId(), TokenRenovacao.hashDe(refreshToken), clock);
        tokenRenovacaoRepository.salvar(token);

        String accessToken = emissorAccessToken.emitir(usuario);
        return new Sessao(accessToken, refreshToken, UsuarioView.de(usuario));
    }
}
