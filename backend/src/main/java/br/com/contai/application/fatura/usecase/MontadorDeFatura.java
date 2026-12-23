package br.com.contai.application.fatura.usecase;

import br.com.contai.application.fatura.dto.FaturaDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.AjusteDeDatas;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import br.com.contai.domain.fatura.model.Fatura;
import br.com.contai.domain.fatura.model.FaturaGravada;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import br.com.contai.domain.fatura.model.ItemDaFatura;
import br.com.contai.domain.fatura.repository.FaturaRepository;
import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.repository.LancamentoRepository;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Junta à fatura calculada o que a tela mostra: nomes das categorias, pagamento e quais datas foram ajustadas. */
@Component
public class MontadorDeFatura {

    private static final Comparator<Compra> POR_DATA =
            Comparator.comparing(Compra::getData).thenComparing(Compra::getCriadoEm);
    private static final Comparator<ItemDaFatura> MAIS_NOVO_PRIMEIRO =
            Comparator.comparing(ItemDaFatura::compra, POR_DATA.reversed());

    private final CompraRepository compraRepository;
    private final CategoriaRepository categoriaRepository;
    private final FaturaRepository faturaRepository;
    private final LancamentoRepository lancamentoRepository;
    private final ContaRepository contaRepository;
    private final Calendario calendario;

    public MontadorDeFatura(
            CompraRepository compraRepository,
            CategoriaRepository categoriaRepository,
            FaturaRepository faturaRepository,
            LancamentoRepository lancamentoRepository,
            ContaRepository contaRepository,
            Calendario calendario) {
        this.compraRepository = compraRepository;
        this.categoriaRepository = categoriaRepository;
        this.faturaRepository = faturaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.contaRepository = contaRepository;
        this.calendario = calendario;
    }

    public FaturaDto montar(Cartao cartao, FaturasDoCartao faturas, YearMonth mes) {
        UUID userId = cartao.getUserId();
        List<Compra> compras = compraRepository.listarPorCartao(cartao.getId(), userId);
        Fatura fatura = faturas.calcular(mes, compras, calendario.hoje());
        Map<UUID, Categoria> categorias = categorias(fatura, userId);
        AjusteDeDatas ajuste = faturas.ciclo().ajustes().getOrDefault(mes, AjusteDeDatas.NENHUM);
        List<FaturaDto.Item> itens = fatura.itens().stream()
                .sorted(MAIS_NOVO_PRIMEIRO)
                .map(item -> item(item, categorias))
                .toList();
        return new FaturaDto(
                cartao.getId(),
                mes,
                fatura.situacao(),
                fatura.datas().fechamento(),
                ajuste.fechamento() != null,
                fatura.datas().vencimento(),
                ajuste.vencimento() != null,
                fatura.creditoAnterior(),
                fatura.total(),
                fatura.quitadaNa(),
                pagamento(cartao, mes),
                itens);
    }

    /** Uma consulta só, e com as arquivadas: sem elas, uma compra antiga apareceria como "Sem categoria". */
    private Map<UUID, Categoria> categorias(Fatura fatura, UUID userId) {
        Set<UUID> ids = fatura.itens().stream()
                .map(item -> item.compra().getCategoriaId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return categoriaRepository.buscarPorIds(ids, userId).stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));
    }

    private static FaturaDto.Item item(ItemDaFatura item, Map<UUID, Categoria> categorias) {
        Compra compra = item.compra();
        UUID categoriaId = compra.getCategoriaId();
        Categoria categoria = categoriaId == null ? null : categorias.get(categoriaId);
        return new FaturaDto.Item(
                compra.getId(),
                compra.getTipo(),
                compra.getData(),
                compra.getDescricao(),
                item.parcela(),
                compra.getParcelas(),
                compra.getParcelasAnteriores(),
                item.valor(),
                compra.getValor(),
                categoria == null ? null : new FaturaDto.Categoria(categoria.getId(), categoria.getNome()),
                compra.getPrimeiraFatura(),
                compra.isFaturaEscolhida());
    }

    private FaturaDto.Pagamento pagamento(Cartao cartao, YearMonth mes) {
        UUID userId = cartao.getUserId();
        Optional<FaturaGravada> gravada = faturaRepository.buscar(cartao.getId(), mes, userId);
        UUID lancamentoId = gravada.map(FaturaGravada::lancamentoId).orElse(null);
        if (lancamentoId == null) {
            return null;
        }
        Optional<Lancamento> lancamento = lancamentoRepository.buscarPorId(lancamentoId, userId);
        Lancamento pagamento = lancamento.orElseThrow();
        Optional<Conta> contaDoPagamento = contaRepository.buscarPorId(pagamento.getContaId(), userId);
        Conta conta = contaDoPagamento.orElseThrow();
        FaturaDto.Conta contaDto = new FaturaDto.Conta(conta.getId(), conta.getNome(), conta.isArquivada());
        return new FaturaDto.Pagamento(lancamentoId, pagamento.getData(), contaDto);
    }
}
