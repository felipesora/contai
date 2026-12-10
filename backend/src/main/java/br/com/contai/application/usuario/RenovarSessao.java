package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.*;
import java.time.Clock;
import java.time.Instant;

/**
 * Troca o refresh token por um novo da mesma família e emite um access token novo (ADR 0018).
 * Reuso de token já trocado há mais de 30 segundos revoga a família inteira: não dá para saber
 * quem é o dono e quem roubou o token. Dentro dos 30 segundos (várias abas renovando juntas), só
 * responde 401. Qualquer falha responde a mesma SessaoInvalidaException, sem dizer o motivo.
 *
 * <p>Ao virar @Service com @Transactional, use noRollbackFor = SessaoInvalidaException.class: a
 * revogação da família acontece antes da exceção e não pode ser desfeita.
 */
public class RenovarSessao {

    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final GeradorTokenAleatorio geradorTokenAleatorio;
    private final EmissorAccessToken emissorAccessToken;
    private final Clock clock;

    public RenovarSessao(
            TokenRenovacaoRepository tokenRenovacaoRepository,
            UsuarioRepository usuarioRepository,
            GeradorTokenAleatorio geradorTokenAleatorio,
            EmissorAccessToken emissorAccessToken,
            Clock clock) {
        this.tokenRenovacaoRepository = tokenRenovacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.geradorTokenAleatorio = geradorTokenAleatorio;
        this.emissorAccessToken = emissorAccessToken;
        this.clock = clock;
    }

    public Sessao executar(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new SessaoInvalidaException();
        }

        TokenRenovacao atual = tokenRenovacaoRepository
                .buscarPorHashParaRenovar(TokenRenovacao.hashDe(refreshToken))
                .orElseThrow(SessaoInvalidaException::new);

        switch (atual.avaliarUso(clock)) {
            case VALIDO -> {}
            case EXPIRADO, REUSO_TOLERADO -> throw new SessaoInvalidaException();
            case REUSO_SUSPEITO -> {
                tokenRenovacaoRepository.revogarFamilia(atual.getFamiliaId(), Instant.now(clock));
                throw new SessaoInvalidaException();
            }
        }

        Usuario usuario = usuarioRepository.buscarPorId(atual.getUserId()).orElseThrow(SessaoInvalidaException::new);
        if (usuario.getSituacao() == Situacao.BLOQUEADO) {
            throw new SessaoInvalidaException();
        }

        String novoValor = geradorTokenAleatorio.gerar();
        TokenRenovacao novo = atual.rotacionar(TokenRenovacao.hashDe(novoValor), clock);
        tokenRenovacaoRepository.salvar(atual); // agora revogado e apontando para o novo
        tokenRenovacaoRepository.salvar(novo);

        String accessToken = emissorAccessToken.emitir(usuario);
        return new Sessao(accessToken, novoValor, UsuarioView.de(usuario));
    }
}
