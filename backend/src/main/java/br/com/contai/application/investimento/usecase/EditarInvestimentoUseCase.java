package br.com.contai.application.investimento.usecase;

import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Nome, tipo, instituição e quanto já estava aplicado no cadastro. */
@Service
@Transactional
public class EditarInvestimentoUseCase {

    private final ProdutosDoUsuario produtos;
    private final ContaRepository contaRepository;
    private final RecalculadorSaldoInicial recalculador;
    private final ConferenciaDoValor conferencia;
    private final DetalharInvestimentoUseCase detalhar;

    public EditarInvestimentoUseCase(
            ProdutosDoUsuario produtos,
            ContaRepository contaRepository,
            RecalculadorSaldoInicial recalculador,
            ConferenciaDoValor conferencia,
            DetalharInvestimentoUseCase detalhar) {
        this.produtos = produtos;
        this.contaRepository = contaRepository;
        this.recalculador = recalculador;
        this.conferencia = conferencia;
        this.detalhar = detalhar;
    }

    public DetalheDoInvestimentoDto executar(
            UUID id, String nome, String tipo, String instituicao, BigDecimal aplicadoInicial) {
        Conta produto = produtos.travarAtivo(id);
        CalculoDoProduto antes = conferencia.calcular(produto);
        produto.editar(nome, instituicao, tipo);
        BigDecimal atual = antes.aplicadoInicial();
        boolean mudou = aplicadoInicial.compareTo(atual) != 0;
        if (mudou) {
            // Um inicial negativo só existe em dado antigo, e não impede de trocar o nome
            if (aplicadoInicial.signum() < 0) {
                throw new RegraDeNegocioException("O valor já aplicado não pode ser negativo.");
            }
            produto.corrigirAplicadoInicial(atual, aplicadoInicial);
        }
        contaRepository.salvar(produto);
        if (mudou) {
            recalculador.recalcular(produto);
            conferencia.conferir(produto, antes);
        }
        return detalhar.executar(id);
    }
}
