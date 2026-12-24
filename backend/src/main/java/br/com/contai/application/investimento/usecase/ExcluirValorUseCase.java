package br.com.contai.application.investimento.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.investimento.repository.ValorInformadoRepository;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O produto volta a usar o valor informado antes deste. */
@Service
@Transactional
public class ExcluirValorUseCase {

    private final ProdutosDoUsuario produtos;
    private final ConferenciaDoValor conferencia;
    private final ValorInformadoRepository valorRepository;

    public ExcluirValorUseCase(
            ProdutosDoUsuario produtos, ConferenciaDoValor conferencia, ValorInformadoRepository valorRepository) {
        this.produtos = produtos;
        this.conferencia = conferencia;
        this.valorRepository = valorRepository;
    }

    public void executar(UUID produtoId, UUID valorId) {
        Conta produto = produtos.travarAtivo(produtoId);
        CalculoDoProduto antes = conferencia.calcular(produto);
        ValorInformado valor = antes.valorInformado(valorId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Valor informado não encontrado."));
        valorRepository.excluir(valor);
        conferencia.conferir(produto, antes);
    }
}
