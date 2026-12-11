package br.com.contai.infra.usuario.persistence;

import br.com.contai.domain.usuario.model.TokenRenovacao;
import br.com.contai.domain.usuario.repository.TokenRenovacaoRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Implementa a porta do domínio com Spring Data, convertendo entre TokenRenovacao e TokenRenovacaoEntity. */
@Repository
public class TokenRenovacaoRepositoryAdapter implements TokenRenovacaoRepository {

    private final TokenRenovacaoJpaRepository jpa;

    TokenRenovacaoRepositoryAdapter(TokenRenovacaoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<TokenRenovacao> buscarPorHash(String hashToken) {
        return jpa.findByHashToken(hashToken).map(TokenRenovacaoEntity::paraDominio);
    }

    /**
     * MANDATORY: exige a transação de quem chamou, sem abrir uma própria. Se abrisse, a trava seria solta
     * logo depois do SELECT e não protegeria a rotação; chamar fora de uma transação é erro, não um lock
     * que não trava nada.
     */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<TokenRenovacao> buscarPorHashParaRenovar(String hashToken) {
        return jpa.buscarPorHashTravando(hashToken).map(TokenRenovacaoEntity::paraDominio);
    }

    @Override
    public void salvar(TokenRenovacao token) {
        jpa.save(TokenRenovacaoEntity.de(token));
    }

    // UPDATE exige transação: entra na de quem chamou ou, sem uma, abre a sua
    @Override
    @Transactional
    public void revogarFamilia(UUID familiaId, Instant em) {
        jpa.revogarFamilia(familiaId, em);
    }

    @Override
    @Transactional
    public void revogarTodosDoUsuario(UUID userId, Instant em) {
        jpa.revogarTodosDoUsuario(userId, em);
    }
}
