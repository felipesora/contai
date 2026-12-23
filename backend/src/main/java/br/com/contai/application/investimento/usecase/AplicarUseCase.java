package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.DataNoProduto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Uma transferência da conta comum para o produto. */
@Service
@Transactional
public class AplicarUseCase {

    private final ProdutosDoUsuario produtos;
    private final CriarTransferenciaUseCase criarTransferencia;
    private final ConferenciaDoValor conferencia;
    private final DetalharInvestimentoUseCase detalhar;
    private final Calendario calendario;

    public AplicarUseCase(
            ProdutosDoUsuario produtos,
            CriarTransferenciaUseCase criarTransferencia,
            ConferenciaDoValor conferencia,
            DetalharInvestimentoUseCase detalhar,
            Calendario calendario) {
        this.produtos = produtos;
        this.criarTransferencia = criarTransferencia;
        this.conferencia = conferencia;
        this.detalhar = detalhar;
        this.calendario = calendario;
    }

    public DetalheDoInvestimentoDto executar(
            UUID produtoId,
            UUID contaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoDaConta) {
        Conta produto = produtos.travarAtivo(produtoId);
        Conta conta = produtos.contaComum(contaId);
        DataNoProduto.validar(produto, data, calendario.hoje());
        CalculoDoProduto antes = conferencia.calcular(produto);
        criarTransferencia.executar(conta.getId(), produtoId, valor, data, descricao, incluidoNoSaldoDaConta, false);
        conferencia.conferir(produto, antes);
        return detalhar.executar(produtoId);
    }
}
