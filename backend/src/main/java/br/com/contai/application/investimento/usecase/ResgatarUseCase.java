package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.DataNoProduto;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Uma transferência do produto para a conta comum. No resgate total, o produto termina em zero (ADR 0030). */
@Service
@Transactional
public class ResgatarUseCase {

    private final ProdutosDoUsuario produtos;
    private final CriarTransferenciaUseCase criarTransferencia;
    private final ConferenciaDoValor conferencia;
    private final ValoresDoProduto valores;
    private final DetalharInvestimentoUseCase detalhar;
    private final Calendario calendario;

    public ResgatarUseCase(
            ProdutosDoUsuario produtos,
            CriarTransferenciaUseCase criarTransferencia,
            ConferenciaDoValor conferencia,
            ValoresDoProduto valores,
            DetalharInvestimentoUseCase detalhar,
            Calendario calendario) {
        this.produtos = produtos;
        this.criarTransferencia = criarTransferencia;
        this.conferencia = conferencia;
        this.valores = valores;
        this.detalhar = detalhar;
        this.calendario = calendario;
    }

    public DetalheDoInvestimentoDto executar(
            UUID produtoId,
            UUID contaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoDaConta,
            boolean total) {
        Conta produto = produtos.travarAtivo(produtoId);
        Conta conta = produtos.contaComum(contaId);
        DataNoProduto.validar(produto, data, calendario.hoje());
        CalculoDoProduto antes = conferencia.calcular(produto);
        if (total) {
            if (antes.temRegistroDepoisDe(data)) {
                throw new RegraDeNegocioException(
                        "Há movimentações depois desta data. Para resgatar tudo, use uma data mais recente.");
            }
            // Antes da transferência: ela precisa contar como feita depois deste valor
            valores.informar(produto, antes, valor, data);
        }
        UUID transferenciaId = criarTransferencia
                .executar(produtoId, conta.getId(), valor, data, descricao, false, incluidoNoSaldoDaConta)
                .transferenciaId();
        conferencia.conferirResgateNovo(produto, antes, transferenciaId);
        return detalhar.executar(produtoId);
    }
}
