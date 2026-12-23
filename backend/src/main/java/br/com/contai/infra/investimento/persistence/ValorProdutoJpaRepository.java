package br.com.contai.infra.investimento.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Spring Data da tabela valor_produto. Só o ValorInformadoRepositoryAdapter usa. */
interface ValorProdutoJpaRepository extends JpaRepository<ValorProdutoEntity, UUID> {

    List<ValorProdutoEntity> findByContaIdInAndUserId(Collection<UUID> contaIds, UUID userId);
}
