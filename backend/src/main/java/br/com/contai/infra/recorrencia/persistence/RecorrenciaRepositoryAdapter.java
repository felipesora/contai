package br.com.contai.infra.recorrencia.persistence;

import br.com.contai.domain.recorrencia.model.Recorrencia;
import br.com.contai.domain.recorrencia.repository.RecorrenciaRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class RecorrenciaRepositoryAdapter implements RecorrenciaRepository {

    private final RecorrenciaJpaRepository jpa;

    RecorrenciaRepositoryAdapter(RecorrenciaJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<Recorrencia> buscarPorId(UUID id, UUID userId) {
        return jpa.findByIdAndUserId(id, userId).map(RecorrenciaEntity::paraDominio);
    }

    /** MANDATORY: fora de transação, a trava seria solta logo depois do SELECT e não protegeria nada. */
    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Recorrencia> buscarPorIdTravando(UUID id, UUID userId) {
        return jpa.buscarPorIdTravando(id, userId).map(RecorrenciaEntity::paraDominio);
    }

    @Override
    public List<Recorrencia> listarNaoEncerradas(UUID userId, YearMonth mesAtual) {
        return jpa.listarNaoEncerradas(userId, mesAtual.atDay(1)).stream()
                .map(RecorrenciaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Recorrencia> listarEncerradas(UUID userId, YearMonth mesAtual) {
        return jpa.listarEncerradas(userId, mesAtual.atDay(1)).stream()
                .map(RecorrenciaEntity::paraDominio)
                .toList();
    }

    @Override
    public List<Recorrencia> listarTodas(UUID userId) {
        return jpa.findByUserId(userId).stream()
                .map(RecorrenciaEntity::paraDominio)
                .toList();
    }

    @Override
    public boolean existePorConta(UUID contaId, UUID userId) {
        return jpa.existsByContaIdAndUserId(contaId, userId);
    }

    @Override
    public boolean existePorCartao(UUID cartaoId, UUID userId) {
        return jpa.existsByCartaoIdAndUserId(cartaoId, userId);
    }

    @Override
    public boolean existePorCategoria(UUID categoriaId, UUID userId) {
        return jpa.existsByCategoriaIdAndUserId(categoriaId, userId);
    }

    @Override
    public void salvar(Recorrencia recorrencia) {
        jpa.save(RecorrenciaEntity.de(recorrencia));
    }

    /** As linhas de ocorrência saem junto, pelo ON DELETE CASCADE da V5. */
    @Override
    public void excluir(Recorrencia recorrencia) {
        jpa.deleteById(recorrencia.getId());
    }
}
