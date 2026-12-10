package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.TokenRenovacao;
import br.com.contai.domain.usuario.TokenRenovacaoRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/** Repositório em memória para os testes dos casos de uso, com o mesmo contrato da interface. */
class TokenRenovacaoRepositoryEmMemoria implements TokenRenovacaoRepository {

    private final Map<UUID, TokenRenovacao> porId = new LinkedHashMap<>();

    @Override
    public Optional<TokenRenovacao> buscarPorHash(String hashToken) {
        return porId.values().stream()
                .filter(t -> t.getHashToken().equals(hashToken))
                .findFirst();
    }

    @Override
    public void salvar(TokenRenovacao token) {
        porId.put(token.getId(), token);
    }

    @Override
    public void revogarFamilia(UUID familiaId, Instant em) {
        revogarOndeVale(t -> t.getFamiliaId().equals(familiaId), em);
    }

    @Override
    public void revogarTodosDoUsuario(UUID userId, Instant em) {
        revogarOndeVale(t -> t.getUserId().equals(userId), em);
    }

    /** Para as verificações dos testes. */
    List<TokenRenovacao> todos() {
        return new ArrayList<>(porId.values());
    }

    /** Um token já revogado mantém o revogadoEm original, como pede o contrato. */
    private void revogarOndeVale(Predicate<TokenRenovacao> criterio, Instant em) {
        for (TokenRenovacao t : todos()) {
            if (criterio.test(t) && t.getRevogadoEm() == null) {
                porId.put(
                        t.getId(),
                        TokenRenovacao.reconstituir(
                                t.getId(),
                                t.getUserId(),
                                t.getHashToken(),
                                t.getFamiliaId(),
                                t.getCriadoEm(),
                                t.getExpiraEm(),
                                t.getFamiliaExpiraEm(),
                                em,
                                t.getSubstituidoPor()));
            }
        }
    }
}
