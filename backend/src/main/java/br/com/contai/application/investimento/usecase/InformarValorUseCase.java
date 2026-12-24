package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.DataNoProduto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** "Atualizar valor": quanto o produto vale num dia. */
@Service
@Transactional
public class InformarValorUseCase {

    private final ProdutosDoUsuario produtos;
    private final ConferenciaDoValor conferencia;
    private final ValoresDoProduto valores;
    private final DetalharInvestimentoUseCase detalhar;
    private final Calendario calendario;

    public InformarValorUseCase(
            ProdutosDoUsuario produtos,
            ConferenciaDoValor conferencia,
            ValoresDoProduto valores,
            DetalharInvestimentoUseCase detalhar,
            Calendario calendario) {
        this.produtos = produtos;
        this.conferencia = conferencia;
        this.valores = valores;
        this.detalhar = detalhar;
        this.calendario = calendario;
    }

    public DetalheDoInvestimentoDto executar(UUID produtoId, BigDecimal valor, LocalDate data) {
        Conta produto = produtos.travarAtivo(produtoId);
        DataNoProduto.validar(produto, data, calendario.hoje());
        CalculoDoProduto antes = conferencia.calcular(produto);
        valores.informar(produto, antes, valor, data);
        conferencia.conferir(produto, antes);
        return detalhar.executar(produtoId);
    }
}
