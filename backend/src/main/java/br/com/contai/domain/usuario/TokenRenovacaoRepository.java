package br.com.contai.domain.usuario;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência dos refresh tokens; a implementação fica na infra. */
public interface TokenRenovacaoRepository {

    /** Busca pelo SHA-256 do valor do cookie (veja {@link TokenRenovacao#hashDe(String)}), nunca pelo valor. */
    Optional<TokenRenovacao> buscarPorHash(String hashToken);

    /** Cria o token, se ainda não existe, ou atualiza todos os campos. */
    void salvar(TokenRenovacao token);

    /**
     * Revoga, com o instante informado, os tokens da família que ainda não foram revogados.
     * Um token já revogado mantém o revogadoEm original: a janela de tolerância do reuso conta a
     * partir dele. Usado no logout e quando um reuso suspeito é detectado.
     */
    void revogarFamilia(UUID familiaId, Instant em);

    /**
     * Revoga, com o instante informado, todos os tokens do usuário que ainda não foram revogados.
     * Usado ao trocar senha, gerar senha temporária e bloquear (ADR 0018).
     */
    void revogarTodosDoUsuario(UUID userId, Instant em);
}
