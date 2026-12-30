package br.com.contai.application.painel.usecase;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.painel.dto.PossoComprarDto;
import br.com.contai.application.painel.dto.PossoComprarDto.Considerado;
import br.com.contai.application.painel.dto.PossoComprarDto.ParcelasExistentes;
import br.com.contai.application.shared.Calendario;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.model.ItemDaFatura;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import br.com.contai.domain.painel.model.AvaliadorDeCompra;
import br.com.contai.domain.painel.model.ContasFixas;
import br.com.contai.domain.painel.model.DadosDosCompromissos;
import br.com.contai.domain.painel.model.FormaNoCartao;
import br.com.contai.domain.painel.model.GastoDoDiaADia;
import br.com.contai.domain.painel.model.LimitesDaCompra;
import br.com.contai.domain.painel.model.MovimentosPrevistos;
import br.com.contai.domain.painel.model.PedidoDeCompra;
import br.com.contai.domain.painel.model.RespostaDaCompra;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Se uma compra cabe e como pagar (ADR 0031). Só busca e prepara os dados: a regra está no {@link AvaliadorDeCompra}.
 *
 * <p>No máximo onze consultas, para qualquer número de parcelas, contas, cartões ou compras: o cartão, as contas ativas
 * e as arquivadas, os saldos, as seis dos {@link CompromissosPendentes} e os lançamentos do período. A compra avaliada só
 * existe na memória e nunca é salva.
 */
@Service
@Transactional(readOnly = true)
public class PossoComprarUseCase {

    private final CartoesDoUsuario cartoes;
    private final ContaRepository contaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final CompromissosPendentes compromissos;
    private final CurrentUser currentUser;
    private final Calendario calendario;
    private final Clock clock;
    private final BigDecimal cdiAnual;

    public PossoComprarUseCase(
            CartoesDoUsuario cartoes,
            ContaRepository contaRepository,
            LancamentoRepository lancamentoRepository,
            CompromissosPendentes compromissos,
            CurrentUser currentUser,
            Calendario calendario,
            Clock clock,
            @Value("${contai.painel.cdi-anual}") BigDecimal cdiAnual) {
        this.cartoes = cartoes;
        this.contaRepository = contaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.compromissos = compromissos;
        this.currentUser = currentUser;
        this.calendario = calendario;
        this.clock = clock;
        this.cdiAnual = cdiAnual;
    }

    /**
     * @param precoAVista nulo se é igual ao {@code valor}
     * @param cartaoId nulo para avaliar só à vista
     */
    public PossoComprarDto executar(BigDecimal valor, BigDecimal precoAVista, int parcelasMaximas, UUID cartaoId) {
        // Busca antes de validar: cartão de outro usuário é 404, e não um erro de regra
        Cartao cartao = cartaoId == null ? null : cartoes.buscarAtivo(cartaoId);
        BigDecimal total = validarPositivo(valor, "O valor da compra deve ser maior que zero.");
        BigDecimal aVista =
                precoAVista == null ? total : validarPositivo(precoAVista, "O preço à vista deve ser maior que zero.");
        if (aVista.compareTo(total) > 0) {
            throw new RegraDeNegocioException("O preço à vista não pode ser maior que o valor da compra.");
        }

        LocalDate hoje = calendario.hoje();
        UUID userId = currentUser.id();
        List<Conta> ativas = contaRepository.listarAtivas(userId);
        Set<UUID> contasDoSaldo = ativas.stream()
                .filter(conta -> conta.getTipo() != TipoConta.INVESTIMENTO)
                .map(Conta::getId)
                .collect(Collectors.toSet());
        BigDecimal saldoAtual = lancamentoRepository.calcularSaldos(contasDoSaldo, userId).values().stream()
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        LocalDate primeiraConta = primeiraConta(ativas, contaRepository.listarArquivadas(userId), hoje);
        int diasDeUso = (int) ChronoUnit.DAYS.between(primeiraConta, hoje);

        DadosDosCompromissos dados = compromissos.buscar();
        GastoDoDiaADia gasto = diasDeUso < LimitesDaCompra.DIAS_PARA_RECOMENDAR
                ? null
                : GastoDoDiaADia.calcular(
                        lancamentoRepository.listarPorPeriodo(
                                GastoDoDiaADia.inicioDoPeriodo(primeiraConta, hoje), hoje.minusDays(1), userId),
                        dados.compras(),
                        dados.ocorrencias(),
                        primeiraConta,
                        hoje);
        ContasFixas fixas = ContasFixas.calcular(dados.recorrencias(), contasDoSaldo, YearMonth.from(hoje));
        Map<YearMonth, BigDecimal> parcelasPorMes = parcelasPorMes(dados, hoje);

        List<Compra> hipoteticas = List.of();
        BigDecimal limiteDisponivel = null;
        LocalDate ate = hoje.plusDays(LimitesDaCompra.DIAS_DE_PROJECAO_DA_DATA);
        CicloDoCartao ciclo = null;
        ParcelasExistentes parcelasExistentes = null;
        if (cartao != null) {
            FaturasDoCartao faturas = dados.faturasDe(cartao);
            List<Compra> doCartao = dados.comprasDe(cartao.getId());
            ciclo = faturas.ciclo();
            limiteDisponivel = FaturasDoCartao.limiteDisponivel(cartao.getLimite(), faturas.calcular(doCartao, hoje));
            // Quando a fatura de hoje já foi paga, a compra recusaria essa fatura, e a pessoa escolheria a seguinte
            YearMonth primeiraFatura = faturas.primeiraQueAceita(faturas.naoMudam(doCartao), hoje);
            parcelasExistentes = new ParcelasExistentes(
                    primeiraFatura, parcelasPorMes.getOrDefault(primeiraFatura, BigDecimal.ZERO.setScale(2)));
            hipoteticas = hipoteticas(cartao, total, parcelasMaximas, primeiraFatura, hoje);
            // Um dia a mais, para saber se o último vencimento é véspera de receber
            LocalDate depoisDaUltima = ciclo.datasDe(hipoteticas.getLast().getUltimaFatura())
                    .vencimento()
                    .plusDays(1);
            ate = depoisDaUltima.isAfter(ate) ? depoisDaUltima : ate;
        }

        MovimentosPrevistos semACompra = MovimentosPrevistos.de(dados.ate(ate, hoje), contasDoSaldo, hoje);
        List<FormaNoCartao> formas = new ArrayList<>();
        for (Compra hipotetica : hipoteticas) {
            formas.add(new FormaNoCartao(
                    FormaNoCartao.parcelasDe(hipotetica, ciclo),
                    MovimentosPrevistos.de(dados.comCompra(hipotetica).ate(ate, hoje), contasDoSaldo, hoje)
                            .movimentos()));
        }

        RespostaDaCompra resposta = AvaliadorDeCompra.avaliar(new PedidoDeCompra(
                hoje,
                total,
                aVista,
                saldoAtual,
                fixas.renda(),
                diasDeUso,
                gasto,
                semACompra.movimentos(),
                semACompra.temReceitaAtrasada(),
                formas,
                parcelasPorMes,
                limiteDisponivel,
                cdiAnual));
        return new PossoComprarDto(
                resposta, new Considerado(saldoAtual, fixas, parcelasExistentes, limiteDisponivel, gasto, diasDeUso));
    }

    private static BigDecimal validarPositivo(BigDecimal valor, String mensagem) {
        BigDecimal validado = Dinheiro.validar(valor);
        if (validado.signum() <= 0) {
            throw new RegraDeNegocioException(mensagem);
        }
        return validado;
    }

    /** O dia em que a pessoa criou a conta mais antiga, no fuso dela. Hoje, se não há nenhuma. */
    private static LocalDate primeiraConta(List<Conta> ativas, List<Conta> arquivadas, LocalDate hoje) {
        return Stream.concat(ativas.stream(), arquivadas.stream())
                .map(conta -> LocalDate.ofInstant(conta.getCriadoEm(), Calendario.FUSO))
                .min(Comparator.naturalOrder())
                .orElse(hoje);
    }

    /** De 1x até o máximo, sem as que teriam parcela de menos de um centavo. */
    private List<Compra> hipoteticas(
            Cartao cartao, BigDecimal valor, int parcelasMaximas, YearMonth primeiraFatura, LocalDate hoje) {
        int maximo =
                valor.movePointRight(2).min(BigDecimal.valueOf(parcelasMaximas)).intValueExact();
        return IntStream.rangeClosed(1, maximo)
                .mapToObj(parcelas -> Compra.criar(
                        cartao,
                        TipoCompra.COMPRA,
                        valor.negate(),
                        parcelas,
                        hoje,
                        null,
                        null,
                        primeiraFatura,
                        false,
                        hoje,
                        clock))
                .toList();
    }

    /**
     * Quanto as compras parceladas ainda pesam em cada mês, em valor positivo e somando todos os cartões. O resto das
     * faturas não entra: já está no gasto do dia a dia.
     */
    private static Map<YearMonth, BigDecimal> parcelasPorMes(DadosDosCompromissos dados, LocalDate hoje) {
        Map<YearMonth, BigDecimal> porMes = new HashMap<>();
        for (Cartao cartao : dados.cartoes()) {
            for (Fatura fatura : dados.faturasDe(cartao).calcular(dados.comprasDe(cartao.getId()), hoje)) {
                if (!fatura.faltaPagar()) {
                    continue;
                }
                for (ItemDaFatura item : fatura.itens()) {
                    if (item.compra().isParcelada()) {
                        porMes.merge(fatura.mesReferencia(), item.valor().negate(), BigDecimal::add);
                    }
                }
            }
        }
        return porMes;
    }
}
