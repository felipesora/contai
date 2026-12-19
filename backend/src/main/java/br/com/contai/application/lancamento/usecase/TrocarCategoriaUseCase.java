package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.lancamento.dto.CategoriaDoLancamentoDto;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Troca só a categoria de uma receita ou despesa, sem receber os outros campos: um valor velho na tela não desfaz
 * uma edição mais nova. Não recalcula o SALDO_INICIAL, porque a categoria não entra no saldo.
 */
@Service
@Transactional
public class TrocarCategoriaUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;
    private final CategoriasDoUsuario categorias;
    private final LancamentoRepository lancamentoRepository;

    public TrocarCategoriaUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            CategoriasDoUsuario categorias,
            LancamentoRepository lancamentoRepository) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.categorias = categorias;
        this.lancamentoRepository = lancamentoRepository;
    }

    /** {@code categoriaId} nulo deixa o lançamento "Sem categoria". */
    public LancamentoDto executar(UUID lancamentoId, UUID categoriaId) {
        Lancamento lancamento = lancamentos.buscar(lancamentoId);
        contas.buscarAtiva(lancamento.getContaId());
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        lancamento.trocarCategoria(categoria);

        lancamentoRepository.salvar(lancamento);
        return LancamentoDto.de(lancamento, CategoriaDoLancamentoDto.de(categoria));
    }
}
