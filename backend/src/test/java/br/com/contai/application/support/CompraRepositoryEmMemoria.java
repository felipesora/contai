package br.com.contai.application.support;

import br.com.contai.domain.cartao.repository.CompraRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Só os cartões que têm compras: guardar as compras vem na issue #175. */
public class CompraRepositoryEmMemoria implements CompraRepository {

    public final Set<UUID> cartoesComCompras = new HashSet<>();

    @Override
    public boolean existePorCartao(UUID cartaoId, UUID userId) {
        return cartoesComCompras.contains(cartaoId);
    }
}
