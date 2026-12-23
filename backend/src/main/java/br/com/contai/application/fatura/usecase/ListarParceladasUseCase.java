package br.com.contai.application.fatura.usecase;

import br.com.contai.application.cartao.usecase.CartoesDoUsuario;
import br.com.contai.application.cartao.usecase.ComprasDoUsuario;
import br.com.contai.application.fatura.dto.ParceladasDto;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.repository.CategoriaRepository;
import br.com.contai.domain.fatura.model.ParceladaEmAndamento;
import java.math.BigDecimal;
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

/**
 * As compras parceladas que a pessoa ainda está pagando num cartão, também no arquivado. São quatro consultas, para
 * qualquer número de compras: cartão, faturas gravadas, compras e categorias.
 */
@Service
@Transactional(readOnly = true)
public class ListarParceladasUseCase {

    private static final Comparator<Compra> MAIS_NOVA_PRIMEIRO = Comparator.comparing(Compra::getData)
            .thenComparing(Compra::getCriadoEm)
            .reversed();
    private static final Comparator<Compra> TERMINA_ANTES_PRIMEIRO =
            Comparator.comparing(Compra::getUltimaFatura).thenComparing(MAIS_NOVA_PRIMEIRO);

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CompraRepository compraRepository;
    private final CategoriaRepository categoriaRepository;
    private final Calendario calendario;

    public ListarParceladasUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CompraRepository compraRepository,
            CategoriaRepository categoriaRepository,
            Calendario calendario) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.compraRepository = compraRepository;
        this.categoriaRepository = categoriaRepository;
        this.calendario = calendario;
    }

    public ParceladasDto executar(UUID cartaoId) {
        Cartao cartao = cartoes.buscar(cartaoId);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        List<ParceladaEmAndamento> parceladas = compras.faturas(cartao).parceladas(doCartao, calendario.hoje()).stream()
                .sorted(Comparator.comparing(ParceladaEmAndamento::compra, TERMINA_ANTES_PRIMEIRO))
                .toList();
        Map<UUID, Categoria> categorias = categorias(parceladas, cartao.getUserId());
        BigDecimal total = parceladas.stream()
                .map(ParceladaEmAndamento::valorRestante)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new ParceladasDto(
                total, parceladas.stream().map(p -> item(p, categorias)).toList());
    }

    /** Com as arquivadas: sem elas, uma compra antiga apareceria como "Sem categoria". */
    private Map<UUID, Categoria> categorias(List<ParceladaEmAndamento> parceladas, UUID userId) {
        Set<UUID> ids = parceladas.stream()
                .map(parcelada -> parcelada.compra().getCategoriaId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return categoriaRepository.buscarPorIds(ids, userId).stream()
                .collect(Collectors.toMap(Categoria::getId, Function.identity()));
    }

    private static ParceladasDto.Item item(ParceladaEmAndamento parcelada, Map<UUID, Categoria> categorias) {
        Compra compra = parcelada.compra();
        UUID categoriaId = compra.getCategoriaId();
        Categoria categoria = categoriaId == null ? null : categorias.get(categoriaId);
        return new ParceladasDto.Item(
                compra.getId(),
                compra.getDescricao(),
                compra.getData(),
                categoria == null ? null : new ParceladasDto.Categoria(categoria.getId(), categoria.getNome()),
                compra.getValor(),
                compra.getParcelas(),
                compra.getParcelasAnteriores(),
                parcelada.restantes().size(),
                parcelada.valorRestante(),
                parcelada.proximaFatura(),
                parcelada.proxima().valor(),
                compra.getUltimaFatura());
    }
}
