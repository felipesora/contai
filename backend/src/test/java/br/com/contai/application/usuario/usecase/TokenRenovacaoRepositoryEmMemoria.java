package br.com.contai.application.usuario.usecase;

import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Repositório em memória para os testes dos casos de uso, com o mesmo contrato da interface. Guarda
 * e devolve cópias, como um banco: rotacionar um token sem chamar salvar não muda o que está guardado.
 */
class TokenRenovacaoRepositoryEmMemoria implements TokenRenovacaoRepository {

    private final Map<UUID, TokenRenovacao> porId = new LinkedHashMap<>();

    @Override
    public Optional<TokenRenovacao> buscarPorHash(String hashToken) {
        return porId.values().stream()
                .filter(t -> t.getHashToken().equals(hashToken))
                .findFirst()
                .map(TokenRenovacaoRepositoryEmMemoria::copiar);
    }

    /** Em memória não há concorrência: a trava do banco não tem o que simular. */
    @Override
    public Optional<TokenRenovacao> buscarPorHashParaRenovar(String hashToken) {
        return buscarPorHash(hashToken);
    }

    @Override
    public void salvar(TokenRenovacao token) {
        porId.put(token.getId(), copiar(token));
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
        return porId.values().stream()
                .map(TokenRenovacaoRepositoryEmMemoria::copiar)
                .toList();
    }

    /** Um token já revogado mantém o revogadoEm original, como pede o contrato. */
    private void revogarOndeVale(Predicate<TokenRenovacao> criterio, Instant em) {
        for (TokenRenovacao t : new ArrayList<>(porId.values())) {
            if (criterio.test(t) && t.getRevogadoEm() == null) {
                porId.put(t.getId(), copiar(t, em));
            }
        }
    }

    private static TokenRenovacao copiar(TokenRenovacao t) {
        return copiar(t, t.getRevogadoEm());
    }

    private static TokenRenovacao copiar(TokenRenovacao t, Instant revogadoEm) {
        return TokenRenovacao.reconstituir(
                t.getId(),
                t.getUserId(),
                t.getHashToken(),
                t.getFamiliaId(),
                t.getCriadoEm(),
                t.getExpiraEm(),
                t.getFamiliaExpiraEm(),
                revogadoEm,
                t.getSubstituidoPor());
    }
}
