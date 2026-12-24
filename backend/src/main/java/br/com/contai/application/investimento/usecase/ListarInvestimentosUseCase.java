package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.InvestimentoDto;
import br.com.contai.application.investimento.dto.InvestimentosDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.NumerosDoInvestimento;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Produtos ativos ou arquivados, com o total só dos pedidos. Três consultas para qualquer número de produtos. */
@Service
@Transactional(readOnly = true)
public class ListarInvestimentosUseCase {

    private final ContaRepository contaRepository;
    private final CalculadoraDeInvestimentos calculadora;
    private final CurrentUser currentUser;

    public ListarInvestimentosUseCase(
            ContaRepository contaRepository, CalculadoraDeInvestimentos calculadora, CurrentUser currentUser) {
        this.contaRepository = contaRepository;
        this.calculadora = calculadora;
        this.currentUser = currentUser;
    }

    public InvestimentosDto executar(boolean arquivados) {
        UUID userId = currentUser.id();
        List<Conta> contas =
                arquivados ? contaRepository.listarArquivadas(userId) : contaRepository.listarAtivas(userId);
        List<Conta> produtos = contas.stream()
                .filter(conta -> conta.getTipo() == TipoConta.INVESTIMENTO)
                .toList();
        Map<UUID, CalculoDoProduto> calculos = calculadora.calcular(produtos, userId);
        List<InvestimentoDto> itens = produtos.stream()
                .map(produto -> InvestimentoDto.de(produto, calculos.get(produto.getId())))
                .toList();
        NumerosDoInvestimento total = NumerosDoInvestimento.somar(
                itens.stream().map(InvestimentoDto::numeros).toList());
        return new InvestimentosDto(total, itens);
    }
}
