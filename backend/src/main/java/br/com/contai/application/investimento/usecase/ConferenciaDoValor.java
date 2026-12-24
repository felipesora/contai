package br.com.contai.application.investimento.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.DataNoProduto;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Nenhuma escrita pode deixar o produto com valor negativo. Confere o resultado, depois de gravar e recalcular: a recusa
 * desfaz a transação.
 */
@Component
public class ConferenciaDoValor {

    private final CalculadoraDeInvestimentos calculadora;

    public ConferenciaDoValor(CalculadoraDeInvestimentos calculadora) {
        this.calculadora = calculadora;
    }

    /** Lido do banco agora: chame antes e depois da escrita. */
    public CalculoDoProduto calcular(Conta produto) {
        return calculadora.calcular(List.of(produto), produto.getUserId()).get(produto.getId());
    }

    public void conferir(Conta produto, CalculoDoProduto antes) {
        if (calcular(produto).ficouNegativo(antes)) {
            throw new RegraDeNegocioException("Com essa mudança o produto ficaria com valor negativo.");
        }
    }

    public void conferirResgateNovo(Conta produto, CalculoDoProduto antes, UUID transferenciaId) {
        CalculoDoProduto depois = calcular(produto);
        if (depois.ficouNegativo(antes)) {
            throw new RegraDeNegocioException(
                    "Este produto vale " + Dinheiro.formatar(antes.numeros().valorAtual())
                            + " no ContAI. Atualize o valor antes ou marque que resgatou tudo.");
        }
        conferirNoDia(depois, null, transferenciaId);
    }

    public void conferirEdicao(Conta produto, CalculoDoProduto antes, UUID transferenciaId) {
        conferir(produto, antes);
        conferirNoDia(calcular(produto), antes, transferenciaId);
    }

    /** Só para resgate. {@code antes} nulo é um resgate novo; numa edição, passa o que não piora. */
    private static void conferirNoDia(CalculoDoProduto depois, CalculoDoProduto antes, UUID transferenciaId) {
        Lancamento linha = depois.movimentacao(transferenciaId).orElseThrow();
        if (linha.getValor().signum() > 0) {
            return;
        }
        BigDecimal sobrou = depois.valorLogoApos(linha);
        BigDecimal sobravaAntes = antes == null
                ? BigDecimal.ZERO
                : antes.valorLogoApos(antes.movimentacao(transferenciaId).orElseThrow());
        if (sobrou.signum() < 0 && sobrou.compareTo(sobravaAntes) < 0) {
            throw new RegraDeNegocioException("Em " + DataNoProduto.formatar(linha.getData())
                    + " este produto valia " + Dinheiro.formatar(sobrou.subtract(linha.getValor()))
                    + " no ContAI. Informe antes quanto ele valia nesse dia.");
        }
    }
}
