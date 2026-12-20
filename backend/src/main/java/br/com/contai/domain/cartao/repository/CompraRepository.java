package br.com.contai.domain.cartao.repository;

import java.util.UUID;

/** Toda busca recebe o userId (ADR 0010). Gravar e listar compras vêm na issue #175. */
public interface CompraRepository {

    boolean existePorCartao(UUID cartaoId, UUID userId);
}
