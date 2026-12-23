package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CartaoDto;
import br.com.contai.application.cartao.dto.ParcelaEmAndamento;
import br.com.contai.application.cartao.dto.ParceladaDoCadastro;
import br.com.contai.application.cartao.dto.ValorInicial;
import br.com.contai.application.conta.usecase.ContasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.CicloDoCartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.RegrasDoCartao;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cria o cartão e, se ele já está em uso, as compras que representam o que já existe nele. Tudo na mesma transação: um
 * cartão sem elas mostraria faturas menores do que as de verdade.
 */
@Service
@Transactional
public class CriarCartaoUseCase {

    private static final String DESCRICAO_DO_VALOR_INICIAL = "Valor inicial da fatura";

    private final ContasDoUsuario contas;
    private final CartaoRepository cartaoRepository;
    private final CompraRepository compraRepository;
    private final Calendario calendario;
    private final Clock clock;

    public CriarCartaoUseCase(
            ContasDoUsuario contas,
            CartaoRepository cartaoRepository,
            CompraRepository compraRepository,
            Calendario calendario,
            Clock clock) {
        this.contas = contas;
        this.cartaoRepository = cartaoRepository;
        this.compraRepository = compraRepository;
        this.calendario = calendario;
        this.clock = clock;
    }

    /** {@code limite} é opcional; as duas listas podem ser vazias. */
    public CartaoDto executar(
            String nome,
            RegrasDoCartao regras,
            UUID contaId,
            BigDecimal limite,
            List<ValorInicial> valoresIniciais,
            List<ParceladaDoCadastro> parceladas,
            List<ParcelaEmAndamento> parcelasNoFormatoAntigo) {
        // Busca antes de validar: conta de outro usuário é 404, e não um erro de regra
        Conta conta = contas.buscar(contaId);
        LocalDate hoje = calendario.hoje();
        Cartao cartao = Cartao.criar(conta.getUserId(), nome, regras, conta, limite, hoje, clock);
        List<Compra> compras = new ArrayList<>();
        compras.addAll(valoresIniciais(cartao, valoresIniciais, hoje));
        compras.addAll(parceladas(cartao, parceladas, hoje));
        compras.addAll(parcelasNoFormatoAntigo(cartao, parcelasNoFormatoAntigo, hoje));

        cartaoRepository.salvar(cartao);
        compras.forEach(compraRepository::salvar);
        FaturasDoCartao faturas = FaturasDoCartao.de(cartao, List.of());
        return CartaoDto.de(cartao, conta, faturas, compras, hoje);
    }

    private List<Compra> valoresIniciais(Cartao cartao, List<ValorInicial> valores, LocalDate hoje) {
        List<YearMonth> emAberto = CicloDoCartao.semAjustes(cartao.getRegras()).faturasAVencer(hoje);
        Set<YearMonth> informados = new HashSet<>();
        List<Compra> compras = new ArrayList<>();
        for (ValorInicial inicial : valores) {
            YearMonth mes = inicial.mesReferencia();
            if (!emAberto.contains(mes)) {
                throw new RegraDeNegocioException("O valor inicial só vale para as faturas em aberto do cartão.");
            }
            if (!informados.add(mes)) {
                throw new RegraDeNegocioException("Informe um só valor inicial para cada fatura.");
            }
            compras.add(compra(cartao, inicial.valor(), 1, DESCRICAO_DO_VALOR_INICIAL, mes, hoje));
        }
        return compras;
    }

    private List<Compra> parceladas(Cartao cartao, List<ParceladaDoCadastro> parceladas, LocalDate hoje) {
        YearMonth atual = CicloDoCartao.semAjustes(cartao.getRegras()).faturaDe(hoje);
        return parceladas.stream()
                .map(parcelada -> Compra.criarEmAndamento(
                        cartao, parcelada.compra().oQueFalta(atual), parcelada.descricao(), null, hoje, clock))
                .toList();
    }

    /** A partir da fatura seguinte à aberta: a parcela da aberta já está no valor inicial dela. */
    private List<Compra> parcelasNoFormatoAntigo(Cartao cartao, List<ParcelaEmAndamento> parcelas, LocalDate hoje) {
        YearMonth aberta = CicloDoCartao.semAjustes(cartao.getRegras()).faturaDe(hoje);
        List<Compra> compras = new ArrayList<>();
        for (ParcelaEmAndamento parcela : parcelas) {
            int faltam = parcela.faltam();
            BigDecimal valorDaParcela = Dinheiro.validar(parcela.valorDaParcela());
            if (faltam < 1) {
                throw new RegraDeNegocioException("Informe quantas parcelas faltam.");
            }
            BigDecimal total = valorDaParcela.multiply(BigDecimal.valueOf(faltam));
            compras.add(compra(cartao, total, faltam, parcela.descricao(), aberta.plusMonths(1), hoje));
        }
        return compras;
    }

    /** Como se a pessoa tivesse escolhido a fatura, porque a data de hoje não diz nada sobre ela. */
    private Compra compra(
            Cartao cartao, BigDecimal valor, int parcelas, String descricao, YearMonth fatura, LocalDate hoje) {
        return Compra.criar(
                cartao, TipoCompra.COMPRA, valor, parcelas, hoje, descricao, null, fatura, true, hoje, clock);
    }
}
