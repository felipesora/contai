package br.com.contai.application.fatura.usecase;

import br.com.contai.application.fatura.dto.CompraPaga;
import br.com.contai.application.fatura.dto.CompraPagaDto;
import br.com.contai.application.shared.port.CurrentUser;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CartaoRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** As compras das faturas pagas no mês, da mais nova para a mais antiga, para o filtro por categoria da tela. */
@Service
@Transactional(readOnly = true)
public class ListarComprasPagasUseCase {

    private final ComprasPagas comprasPagas;
    private final CartaoRepository cartaoRepository;
    private final ContaRepository contaRepository;
    private final CategoriaRepository categoriaRepository;
    private final CurrentUser currentUser;

    public ListarComprasPagasUseCase(
            ComprasPagas comprasPagas,
            CartaoRepository cartaoRepository,
            ContaRepository contaRepository,
            CategoriaRepository categoriaRepository,
            CurrentUser currentUser) {
        this.comprasPagas = comprasPagas;
        this.cartaoRepository = cartaoRepository;
        this.contaRepository = contaRepository;
        this.categoriaRepository = categoriaRepository;
        this.currentUser = currentUser;
    }

    public List<CompraPagaDto> executar(YearMonth mes) {
        UUID userId = currentUser.id();
        List<CompraPaga> pagas = comprasPagas.noMes(mes, userId);
        Set<UUID> idsDeCartoes = ids(pagas, paga -> paga.compra().getCartaoId());
        Set<UUID> idsDeContas = ids(pagas, paga -> paga.pagamento().getContaId());
        Set<UUID> idsDeCategorias = ids(pagas, paga -> paga.compra().getCategoriaId());
        Map<UUID, Cartao> cartoes = porId(cartaoRepository.buscarPorIds(idsDeCartoes, userId), Cartao::getId);
        Map<UUID, Conta> contas = porId(contaRepository.buscarPorIds(idsDeContas, userId), Conta::getId);
        Map<UUID, Categoria> categorias =
                porId(categoriaRepository.buscarPorIds(idsDeCategorias, userId), Categoria::getId);

        Comparator<CompraPaga> porData =
                Comparator.comparing(paga -> paga.compra().getData());
        return pagas.stream()
                .sorted(porData.reversed())
                .map(paga -> dto(paga, cartoes, contas, categorias))
                .toList();
    }

    private static Set<UUID> ids(List<CompraPaga> pagas, Function<CompraPaga, UUID> id) {
        return pagas.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static <T> Map<UUID, T> porId(List<T> itens, Function<T, UUID> id) {
        return itens.stream().collect(Collectors.toMap(id, Function.identity()));
    }

    private static CompraPagaDto dto(
            CompraPaga paga, Map<UUID, Cartao> cartoes, Map<UUID, Conta> contas, Map<UUID, Categoria> categorias) {
        Compra compra = paga.compra();
        Cartao cartao = cartoes.get(compra.getCartaoId());
        Conta conta = contas.get(paga.pagamento().getContaId());
        UUID categoriaId = compra.getCategoriaId();
        Categoria categoria = categoriaId == null ? null : categorias.get(categoriaId);
        LocalDate dataPagamento = paga.pagamento().getData();
        return new CompraPagaDto(
                compra.getId(),
                new CompraPagaDto.Cartao(cartao.getId(), cartao.getNome()),
                paga.mesFatura(),
                compra.getTipo(),
                compra.getData(),
                dataPagamento,
                compra.getDescricao(),
                paga.parcela(),
                compra.getParcelas(),
                compra.getParcelasAnteriores(),
                paga.valor(),
                new CompraPagaDto.Conta(conta.getId(), conta.getNome(), conta.isArquivada()),
                categoria == null ? null : new CompraPagaDto.Categoria(categoria.getId(), categoria.getNome()));
    }
}
