package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.DataNoProduto;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.investimento.repository.ValorInformadoRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Corrige um valor informado. Uma data que já tem outro valor é recusada, e não substituída. */
@Service
@Transactional
public class EditarValorUseCase {

    private final ProdutosDoUsuario produtos;
    private final ConferenciaDoValor conferencia;
    private final ValorInformadoRepository valorRepository;
    private final DetalharInvestimentoUseCase detalhar;
    private final Calendario calendario;

    public EditarValorUseCase(
            ProdutosDoUsuario produtos,
            ConferenciaDoValor conferencia,
            ValorInformadoRepository valorRepository,
            DetalharInvestimentoUseCase detalhar,
            Calendario calendario) {
        this.produtos = produtos;
        this.conferencia = conferencia;
        this.valorRepository = valorRepository;
        this.detalhar = detalhar;
        this.calendario = calendario;
    }

    public DetalheDoInvestimentoDto executar(UUID produtoId, UUID valorId, BigDecimal valor, LocalDate data) {
        Conta produto = produtos.travarAtivo(produtoId);
        CalculoDoProduto antes = conferencia.calcular(produto);
        ValorInformado atual = antes.valorInformado(valorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Valor informado não encontrado."));
        DataNoProduto.validarEdicao(produto, atual.data(), data, calendario.hoje());
        if (antes.valorDoDia(data).filter(v -> !v.id().equals(valorId)).isPresent()) {
            throw new RegraDeNegocioException("Já existe um valor informado nesse dia.");
        }
        valorRepository.salvar(atual.editar(valor, data));
        conferencia.conferir(produto, antes);
        return detalhar.executar(produtoId);
    }
}
