package br.com.contai.application.investimento.usecase;

import br.com.contai.application.investimento.dto.DetalheDoInvestimentoDto;
import br.com.contai.application.lancamento.usecase.CriarTransferenciaUseCase;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cadastra um produto, com o que já estava aplicado ou com uma primeira aplicação, na mesma transação. */
@Service
@Transactional
public class CriarInvestimentoUseCase {

    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final ProdutosDoUsuario produtos;
    private final CriarTransferenciaUseCase criarTransferencia;
    private final ConferenciaDoValor conferencia;
    private final ValoresDoProduto valores;
    private final DetalharInvestimentoUseCase detalhar;
    private final CurrentUser currentUser;
    private final Calendario calendario;
    private final Clock clock;

    public CriarInvestimentoUseCase(
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            ProdutosDoUsuario produtos,
            CriarTransferenciaUseCase criarTransferencia,
            ConferenciaDoValor conferencia,
            ValoresDoProduto valores,
            DetalharInvestimentoUseCase detalhar,
            CurrentUser currentUser,
            Calendario calendario,
            Clock clock) {
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.produtos = produtos;
        this.criarTransferencia = criarTransferencia;
        this.conferencia = conferencia;
        this.valores = valores;
        this.detalhar = detalhar;
        this.currentUser = currentUser;
        this.calendario = calendario;
        this.clock = clock;
    }

    /** @param valorHoje opcional; vira um valor informado de hoje */
    public DetalheDoInvestimentoDto comJaAplicado(
            String nome, String tipo, String instituicao, BigDecimal aplicado, BigDecimal valorHoje) {
        if (aplicado.signum() <= 0) {
            throw new RegraDeNegocioException("O valor já aplicado precisa ser maior que zero.");
        }
        LocalDate hoje = calendario.hoje();
        Conta produto = criar(nome, tipo, instituicao, aplicado, hoje);
        if (valorHoje != null) {
            valores.informar(produto, conferencia.calcular(produto), valorHoje, hoje);
        }
        return detalhar.executar(produto.getId());
    }

    /** O acompanhamento começa no dia da aplicação, que pode ser passado: antes dela, o produto não valia nada. */
    public DetalheDoInvestimentoDto comAplicacao(
            String nome,
            String tipo,
            String instituicao,
            UUID contaId,
            BigDecimal valor,
            LocalDate data,
            boolean incluidoNoSaldoDaConta) {
        Conta conta = produtos.contaComum(contaId);
        Conta produto = criar(nome, tipo, instituicao, BigDecimal.ZERO, data);
        criarTransferencia.executar(conta.getId(), produto.getId(), valor, data, null, incluidoNoSaldoDaConta, false);
        return detalhar.executar(produto.getId());
    }

    private Conta criar(String nome, String tipo, String instituicao, BigDecimal aplicado, LocalDate dataReferencia) {
        UUID userId = currentUser.id();
        Conta produto =
                Conta.criar(userId, nome, TipoConta.INVESTIMENTO, instituicao, tipo, aplicado, dataReferencia, clock);
        contaRepository.salvar(produto);
        lancamentoRepository.salvar(Lancamento.criarSaldoInicial(
                userId, produto.getId(), produto.getSaldoInformado(), dataReferencia, clock));
        return produto;
    }
}
