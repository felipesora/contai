package br.com.contai.infra.cartao.persistence;

import br.com.contai.domain.cartao.repository.CompraRepository;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class CompraRepositoryAdapter implements CompraRepository {

    private final CartaoJpaRepository jpa;

    CompraRepositoryAdapter(CartaoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public boolean existePorCartao(UUID cartaoId, UUID userId) {
        return jpa.temCompras(cartaoId, userId);
    }
}
