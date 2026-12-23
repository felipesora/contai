package br.com.contai.application.support;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.cartao.usecase.CriarCartaoUseCase;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.categoria.usecase.CriarCategoriaUseCase;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.conta.usecase.CriarContaUseCase;
import br.com.contai.application.conta.usecase.RecalculadorSaldoInicial;
import br.com.contai.application.fatura.usecase.ComprasPagas;
import br.com.contai.application.recorrencia.usecase.DestinosDoUsuario;
import br.com.contai.application.recorrencia.usecase.OcorrenciasDoUsuario;
import br.com.contai.application.recorrencia.usecase.RecorrenciasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.model.RegraDeData;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Peças comuns dos testes dos casos de uso de conta, lançamento, categoria, recorrência e cartão: repositórios em
 * memória, relógio parado, duas pessoas (Ana e Bia) e a troca de quem está logado.
 */
public class CenarioContas {

    // Em UTC já é 15/12, mas em São Paulo ainda são 22h de 14/12
    public static final Instant AGORA = Instant.parse("2026-12-15T01:00:00Z");
    public static final LocalDate HOJE = LocalDate.of(2026, 12, 14);
    public static final LocalDate AMANHA = HOJE.plusDays(1);
    /** Data de referência de uma conta criada antes de hoje: ver {@link #conta(String, String, LocalDate)}. */
    public static final LocalDate DIA_10 = LocalDate.of(2026, 12, 10);
    /** O mês de {@link #HOJE} em São Paulo. */
    public static final YearMonth MES_ATUAL = YearMonth.of(2026, 12);

    public final Clock clock = Clock.fixed(AGORA, ZoneOffset.UTC);
    public final Calendario calendario = new Calendario(clock);
    public final UUID ana = UUID.randomUUID();
    public final UUID bia = UUID.randomUUID();
    public final ContaRepositoryEmMemoria contas = new ContaRepositoryEmMemoria();
    public final LancamentoRepositoryEmMemoria lancamentos = new LancamentoRepositoryEmMemoria(contas);
    public final CategoriaRepositoryEmMemoria categorias = new CategoriaRepositoryEmMemoria();
    public final RecorrenciaRepositoryEmMemoria recorrencias = new RecorrenciaRepositoryEmMemoria();
    public final OcorrenciaRepositoryEmMemoria ocorrencias = new OcorrenciaRepositoryEmMemoria();
    public final CartaoRepositoryEmMemoria cartoes = new CartaoRepositoryEmMemoria();
    public final CompraRepositoryEmMemoria compras = new CompraRepositoryEmMemoria();
    public final FaturaRepositoryEmMemoria faturas = new FaturaRepositoryEmMemoria();
    public final ValorInformadoRepositoryEmMemoria valoresInformados = new ValorInformadoRepositoryEmMemoria();

    private UUID logado = ana;

    public final CurrentUser usuarioLogado = () -> logado;
    public final ContasDoUsuario contasDoUsuario = new ContasDoUsuario(contas, lancamentos, usuarioLogado);
    public final RecalculadorSaldoInicial recalculador = new RecalculadorSaldoInicial(lancamentos);
    public final CategoriasDoUsuario categoriasDoUsuario = new CategoriasDoUsuario(categorias, usuarioLogado);
    public final RecorrenciasDoUsuario recorrenciasDoUsuario =
            new RecorrenciasDoUsuario(recorrencias, usuarioLogado, calendario);
    public final OcorrenciasDoUsuario ocorrenciasDoUsuario =
            new OcorrenciasDoUsuario(recorrenciasDoUsuario, ocorrencias, clock);
    public final CartoesDoUsuario cartoesDoUsuario = new CartoesDoUsuario(cartoes, usuarioLogado);
    public final DestinosDoUsuario destinosDoUsuario = new DestinosDoUsuario(contasDoUsuario, cartoesDoUsuario);
    public final ComprasDoUsuario comprasDoUsuario = new ComprasDoUsuario(compras, faturas, usuarioLogado);
    public final ComprasPagas comprasPagas = new ComprasPagas(lancamentos, faturas, compras, cartoes);

    public void entrarComo(UUID usuario) {
        logado = usuario;
    }

    /** Conta corrente criada pelo caso de uso, como o usuário logado, já com o SALDO_INICIAL. */
    public UUID conta(String nome, String saldoDeHoje) {
        return new CriarContaUseCase(contas, lancamentos, usuarioLogado, calendario, clock)
                .executar(nome, TipoConta.CORRENTE, null, null, new BigDecimal(saldoDeHoje))
                .id();
    }

    /** Conta de investimento criada pelo caso de uso, como o usuário logado, já com o SALDO_INICIAL. */
    public UUID contaDeInvestimento(String nome, String saldoDeHoje) {
        return new CriarContaUseCase(contas, lancamentos, usuarioLogado, calendario, clock)
                .executar(nome, TipoConta.INVESTIMENTO, null, "CDB", new BigDecimal(saldoDeHoje))
                .id();
    }

    /**
     * Transforma uma conta em investimento, direto no repositório: é como ficam a receita, a despesa e a recorrência
     * de antes da ADR 0030, que hoje os casos de uso recusam.
     */
    public void virarInvestimento(UUID contaId) {
        Conta c = contas.guardada(contaId).orElseThrow();
        contas.salvar(Conta.reconstituir(
                c.getId(),
                c.getUserId(),
                c.getNome(),
                TipoConta.INVESTIMENTO,
                c.getInstituicao(),
                "CDB",
                c.getSaldoInformado(),
                c.getDataReferencia(),
                c.isArquivada(),
                c.getCriadoEm()));
    }

    /**
     * Conta criada pelo caso de uso num dia anterior, com o saldo informado naquele dia. Lançamento de hoje fica
     * depois da data de referência e muda o saldo, sem precisar de data futura.
     */
    public UUID conta(String nome, String saldoInformado, LocalDate dataReferencia) {
        Clock naqueleDia =
                Clock.fixed(dataReferencia.atTime(12, 0).atZone(Calendario.FUSO).toInstant(), ZoneOffset.UTC);
        return new CriarContaUseCase(contas, lancamentos, usuarioLogado, new Calendario(naqueleDia), naqueleDia)
                .executar(nome, TipoConta.CORRENTE, null, null, new BigDecimal(saldoInformado))
                .id();
    }

    /** Categoria criada pelo caso de uso, como o usuário logado; devolve o id. */
    public UUID categoria(String nome, TipoCategoria tipo) {
        return new CriarCategoriaUseCase(categoriasDoUsuario, categorias, usuarioLogado, clock)
                .executar(nome, tipo)
                .id();
    }

    /** Cartão que fecha 5 e vence 10, criado pelo caso de uso, como o usuário logado; devolve o id. */
    public UUID cartao(String nome, UUID contaId) {
        RegrasDoCartao regras = new RegrasDoCartao(RegraDeData.diaFixo(5), RegraDeData.diaFixo(10));
        return new CriarCartaoUseCase(contasDoUsuario, cartoes, compras, calendario, clock)
                .executar(nome, regras, contaId, null, List.of(), List.of(), List.of())
                .id();
    }

    /** Marca a fatura como paga, direto no repositório: sem lançamento, para os testes só de compra. */
    public void pagarFatura(UUID cartaoId, YearMonth mes) {
        Cartao cartao = cartoes.guardado(cartaoId).orElseThrow();
        FaturaGravada fatura = FaturaGravada.nova(cartao, mes, clock);
        faturas.salvar(fatura.comPagamento(UUID.randomUUID()));
    }

    /** Saldo como o banco calcula: a soma de todos os lançamentos da conta. */
    public BigDecimal saldo(UUID contaId) {
        return lancamentos.todos().stream()
                .filter(l -> l.getContaId().equals(contaId))
                .map(Lancamento::getValor)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Lancamento saldoInicial(UUID contaId) {
        return lancamentosDaConta(contaId).stream()
                .filter(l -> l.getTipo() == TipoLancamento.SALDO_INICIAL)
                .findFirst()
                .orElseThrow();
    }

    public List<Lancamento> lancamentosDaConta(UUID contaId) {
        return lancamentos.todos().stream()
                .filter(l -> l.getContaId().equals(contaId))
                .toList();
    }
}
