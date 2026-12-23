package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto.Item;
import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto.Tipo;
import br.com.contai.application.investimento.dto.InvestimentoDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.investimento.model.CalculoDoProduto;
import br.com.contai.domain.investimento.model.CalculoDoProduto.Evento;
import br.com.contai.domain.investimento.model.ValorInformado;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.lancamento.repository.LancamentoRepository.OutraConta;
import br.com.contai.domain.shared.exception.RecursoNaoEncontradoException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Quatro consultas para qualquer tamanho de histórico: produto, lançamentos, valores e as outras contas. */
@Service
@Transactional(readOnly = true)
public class DetalharInvestimentoUseCase {

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CalculadoraDeInvestimentos calculadora;
    private final CurrentUser currentUser;

    public DetalharInvestimentoUseCase(
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            CalculadoraDeInvestimentos calculadora,
            CurrentUser currentUser) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.calculadora = calculadora;
        this.currentUser = currentUser;
    }

    /** Também de produto arquivado. */
    public DetalheDoInvestimentoDto executar(UUID id) {
        Conta produto = contaRepository
                .buscarPorId(id, currentUser.id())
                .filter(conta -> conta.getTipo() == TipoConta.INVESTIMENTO)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Investimento não encontrado."));
        CalculoDoProduto calculo =
                calculadora.calcular(List.of(produto), produto.getUserId()).get(produto.getId());
        List<Evento> historico = calculo.historico();
        Map<UUID, OutraConta> outrasContas = outrasContas(produto, historico);
        return new DetalheDoInvestimentoDto(
                InvestimentoDto.de(produto, calculo),
                historico.stream()
                        .map(evento -> evento.valor() != null
                                ? valorInformado(evento.valor(), calculo)
                                : movimento(evento.lancamento(), outrasContas))
                        .toList());
    }

    private Map<UUID, OutraConta> outrasContas(Conta produto, List<Evento> historico) {
        List<UUID> transferenciaIds = historico.stream()
                .map(Evento::lancamento)
                .filter(Objects::nonNull)
                .map(Lancamento::getTransferenciaId)
                .filter(Objects::nonNull)
                .toList();
        return lancamentoRepository.buscarOutrasContas(transferenciaIds, produto.getId(), produto.getUserId()).stream()
                .collect(Collectors.toMap(OutraConta::transferenciaId, Function.identity()));
    }

    private static Item valorInformado(ValorInformado valor, CalculoDoProduto calculo) {
        return new Item(
                Tipo.VALOR, valor.id(), null, valor.data(), valor.valor(), calculo.variacao(valor), null, null, null);
    }

    private static Item movimento(Lancamento lancamento, Map<UUID, OutraConta> outrasContas) {
        UUID transferenciaId = lancamento.getTransferenciaId();
        OutraConta outra = transferenciaId == null ? null : outrasContas.get(transferenciaId);
        return new Item(
                tipo(lancamento),
                lancamento.getId(),
                transferenciaId,
                lancamento.getData(),
                lancamento.getValor().abs(),
                null,
                lancamento.getDescricao(),
                outra == null ? null : outra.incluidoNoSaldoInicial(),
                outra == null
                        ? null
                        : new DetalheDoInvestimentoDto.Conta(outra.contaId(), outra.nome(), outra.arquivada()));
    }

    private static Tipo tipo(Lancamento lancamento) {
        return switch (lancamento.getTipo()) {
            case TRANSFERENCIA -> lancamento.getValor().signum() > 0 ? Tipo.APLICACAO : Tipo.RESGATE;
            case RECEITA -> Tipo.RECEITA;
            case DESPESA -> Tipo.DESPESA;
            // Nunca existiram num produto: o pagamento é recusado desde a ADR 0027, e o saldo inicial não vem no
            // histórico
            case SALDO_INICIAL, PAGAMENTO_FATURA ->
                throw new IllegalStateException("O lançamento " + lancamento.getId() + " não cabe no histórico.");
        };
    }
}
