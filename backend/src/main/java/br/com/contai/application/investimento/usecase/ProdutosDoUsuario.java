package br.com.contai.application.investimento.usecase;

import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Busca o produto para uma escrita, travado até o fim da transação: sem a trava, dois resgates ao mesmo tempo passariam
 * os dois pela conferência do valor. Produto de outro usuário, ou conta comum, é 404 (ADR 0010).
 */
@Component
public class ProdutosDoUsuario {

    private final ContaRepository contaRepository;
    private final ContasDoUsuario contas;
    private final CurrentUser currentUser;

    public ProdutosDoUsuario(ContaRepository contaRepository, ContasDoUsuario contas, CurrentUser currentUser) {
        this.contaRepository = contaRepository;
        this.contas = contas;
        this.currentUser = currentUser;
    }

    public Conta travar(UUID produtoId) {
        return travarSeForProduto(produtoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Investimento não encontrado."));
    }

    public Conta travarAtivo(UUID produtoId) {
        Conta produto = travar(produtoId);
        exigirAtivo(produto);
        return produto;
    }

    /** Vazio também para conta comum, que não é travada. */
    Optional<Conta> travarSeForProduto(UUID contaId) {
        return contaRepository.buscarInvestimentoTravando(contaId, currentUser.id());
    }

    static void exigirAtivo(Conta produto) {
        if (produto.isArquivada()) {
            throw new RegraDeNegocioException("Este produto está arquivado. Desarquive-o para mudar algo.");
        }
    }

    /** De onde sai a aplicação ou onde cai o resgate: ativa, do usuário e que não seja outro produto. */
    public Conta contaComum(UUID contaId) {
        Conta conta = contas.buscarAtiva(contaId);
        if (conta.getTipo() == TipoConta.INVESTIMENTO) {
            throw new RegraDeNegocioException("Escolha uma conta comum: não dá para transferir entre dois produtos.");
        }
        return conta;
    }
}
