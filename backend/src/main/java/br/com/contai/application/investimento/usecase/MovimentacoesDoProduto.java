package br.com.contai.application.investimento.usecase;

import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.OutraConta;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/** Parte comum de editar e excluir uma aplicação ou um resgate. */
@Component
public class MovimentacoesDoProduto {

    private final ProdutosDoUsuario produtos;
    private final LancamentoRepository lancamentoRepository;
    private final ConferenciaDoValor conferencia;
    private final CurrentUser currentUser;

    public MovimentacoesDoProduto(
            ProdutosDoUsuario produtos,
            LancamentoRepository lancamentoRepository,
            ConferenciaDoValor conferencia,
            CurrentUser currentUser) {
        this.produtos = produtos;
        this.lancamentoRepository = lancamentoRepository;
        this.conferencia = conferencia;
        this.currentUser = currentUser;
    }

    /** Um produto envolvido e como ele estava antes da escrita. */
    public record Envolvido(Conta produto, CalculoDoProduto antes) {}

    /** @param outro nulo, a não ser numa transferência entre dois produtos, de antes da ADR 0030 */
    public record Movimentacao(Envolvido produto, Envolvido outro) {

        public List<Envolvido> envolvidos() {
            return outro == null ? List.of(produto) : List.of(produto, outro);
        }

        /** Se o dinheiro entrou no produto. */
        public boolean aplicacao(UUID transferenciaId) {
            return linha(transferenciaId).getValor().signum() > 0;
        }

        public Lancamento linha(UUID transferenciaId) {
            return produto.antes().movimentacao(transferenciaId).orElseThrow();
        }
    }

    /** Trava o produto e, se a outra conta também for produto, os dois. Transferência que não é deste produto: 404. */
    public Movimentacao travar(UUID produtoId, UUID transferenciaId) {
        UUID outraId = outraConta(produtoId, transferenciaId);
        // Sempre na mesma ordem: duas edições em sentidos contrários esperariam uma pela outra
        Map<UUID, Conta> travados = Stream.of(produtoId, outraId)
                .sorted()
                .map(produtos::travarSeForProduto)
                .flatMap(Optional::stream)
                .collect(Collectors.toMap(Conta::getId, Function.identity()));
        Conta produto = travados.get(produtoId);
        if (produto == null) {
            throw new RecursoNaoEncontradoException("Investimento não encontrado.");
        }
        ProdutosDoUsuario.exigirAtivo(produto);
        Envolvido principal = new Envolvido(produto, conferencia.calcular(produto));
        // Outra requisição pode ter excluído a transferência enquanto esta esperava a trava
        principal.antes().movimentacao(transferenciaId).orElseThrow(MovimentacoesDoProduto::naoEncontrada);
        Conta outro = travados.get(outraId);
        return new Movimentacao(principal, outro == null ? null : new Envolvido(outro, conferencia.calcular(outro)));
    }

    /** Pela projeção, que não deixa no Hibernate um lançamento lido antes da trava. */
    private UUID outraConta(UUID produtoId, UUID transferenciaId) {
        List<OutraConta> outras =
                lancamentoRepository.buscarOutrasContas(List.of(transferenciaId), produtoId, currentUser.id());
        // Se a transferência não for deste produto, vêm as duas contas dela
        if (outras.size() != 1) {
            throw naoEncontrada();
        }
        return outras.getFirst().contaId();
    }

    private static RecursoNaoEncontradoException naoEncontrada() {
        return new RecursoNaoEncontradoException("Movimentação não encontrada.");
    }
}
