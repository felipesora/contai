package br.com.contai.infra.investimento.persistence;

import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.investimento.repository.ValorInformadoRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
public class ValorInformadoRepositoryAdapter implements ValorInformadoRepository {

    private final ValorProdutoJpaRepository jpa;

    ValorInformadoRepositoryAdapter(ValorProdutoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public List<ValorInformado> listarPorContas(Collection<UUID> contaIds, UUID userId) {
        if (contaIds.isEmpty()) {
            return List.of(); // "in ()" vazio não é SQL válido
        }
        return jpa.findByContaIdInAndUserId(contaIds, userId).stream()
                .map(ValorProdutoEntity::paraDominio)
                .toList();
    }

    @Override
    public void salvar(ValorInformado valor) {
        jpa.save(ValorProdutoEntity.de(valor));
    }

    @Override
    public void excluir(ValorInformado valor) {
        jpa.deleteById(valor.id());
    }
}
