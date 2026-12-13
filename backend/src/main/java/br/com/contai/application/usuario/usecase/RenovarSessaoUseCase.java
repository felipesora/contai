package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.dto.SessaoDto;
import br.com.contai.application.usuario.dto.UsuarioDto;
import br.com.contai.application.usuario.exception.SessaoInvalidaException;
import br.com.contai.application.usuario.port.EmissorAccessToken;
import br.com.contai.application.usuario.port.GeradorTokenAleatorio;
import br.com.contai.domain.usuario.model.Situacao;
import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.model.Usuario;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import br.com.contai.domain.usuario.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca o refresh token por um novo da mesma família e emite um access token novo (ADR 0018).
 * Reuso de token já trocado há mais de 30 segundos revoga a família inteira: não dá para saber
 * quem é o dono e quem roubou o token. Dentro dos 30 segundos (várias abas renovando juntas), só
 * responde 401. Qualquer falha responde a mesma SessaoInvalidaException, sem dizer o motivo.
 *
 * <p>Ao virar @Service com @Transactional, use noRollbackFor = SessaoInvalidaException.class: a
 * revogação da família acontece antes da exceção e não pode ser desfeita.
 */
@Service
@Transactional(noRollbackFor = SessaoInvalidaException.class)
public class RenovarSessaoUseCase {

    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final GeradorTokenAleatorio geradorTokenAleatorio;
    private final EmissorAccessToken emissorAccessToken;
    private final Clock clock;

    public RenovarSessaoUseCase(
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

    public SessaoDto executar(String refreshToken) {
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
        return new SessaoDto(accessToken, novoValor, UsuarioDto.de(usuario));
    }
}
