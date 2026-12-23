package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.lancamento.dto.CategoriaDoLancamentoDto;
import br.com.contai.application.lancamento.dto.LancamentoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EditarLancamentoUseCase {

    private final LancamentosDoUsuario lancamentos;
    private final ContasDoUsuario contas;
    private final CategoriasDoUsuario categorias;
    private final LancamentoRepository lancamentoRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final Calendario calendario;

    public EditarLancamentoUseCase(
            LancamentosDoUsuario lancamentos,
            ContasDoUsuario contas,
            CategoriasDoUsuario categorias,
            LancamentoRepository lancamentoRepository,
            RecalculadorSaldoInicial recalculador,
            Calendario calendario) {
        this.lancamentos = lancamentos;
        this.contas = contas;
        this.categorias = categorias;
        this.lancamentoRepository = lancamentoRepository;
        this.recalculador = recalculador;
        this.calendario = calendario;
    }

    /** {@code categoriaId} nulo tira a categoria do lançamento. */
    public LancamentoDto executar(
            UUID lancamentoId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            UUID categoriaId,
            boolean incluidoNoSaldoInicial) {
        Lancamento lancamento = lancamentos.buscar(lancamentoId);
        Conta conta = contas.buscarAtivaComum(lancamento.getContaId());
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        lancamento.editar(valor, data, descricao, categoria, incluidoNoSaldoInicial, calendario.hoje());

        lancamentoRepository.salvar(lancamento);
        recalculador.recalcular(conta);
        return LancamentoDto.de(lancamento, CategoriaDoLancamentoDto.de(categoria));
    }
}
