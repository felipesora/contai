package br.com.contai.application.usuario.usecase;

import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logout (ADR 0018): revoga a família do refresh token apresentado. Parte só do cookie de refresh,
 * para funcionar mesmo com o access token vencido. Nunca lança exceção: token ausente, desconhecido,
 * expirado ou já revogado já é uma sessão encerrada. Outras sessões do mesmo usuário continuam
 * valendo; o access token atual vale até expirar (no máximo 15 minutos).
 */
@Service
@Transactional
public class SairUseCase {

    private final TokenRenovacaoRepository tokenRenovacaoRepository;
    private final Clock clock;

    public SairUseCase(TokenRenovacaoRepository tokenRenovacaoRepository, Clock clock) {
        this.tokenRenovacaoRepository = tokenRenovacaoRepository;
        this.clock = clock;
    }

    public void executar(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }

        tokenRenovacaoRepository
                .buscarPorHash(TokenRenovacao.hashDe(refreshToken))
                .ifPresent(token -> tokenRenovacaoRepository.revogarFamilia(token.getFamiliaId(), Instant.now(clock)));
    }
}
