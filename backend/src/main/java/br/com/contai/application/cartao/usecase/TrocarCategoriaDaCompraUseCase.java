package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Vale mesmo com a fatura paga ou o cartão arquivado: a categoria não muda o total da fatura. */
@Service
@Transactional
public class TrocarCategoriaDaCompraUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CategoriasDoUsuario categorias;
    private final CompraRepository compraRepository;

    public TrocarCategoriaDaCompraUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CategoriasDoUsuario categorias,
            CompraRepository compraRepository) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.categorias = categorias;
        this.compraRepository = compraRepository;
    }

    /** {@code categoriaId} nulo deixa a compra "Sem categoria". */
    public CompraDto executar(UUID compraId, UUID categoriaId) {
        // Trava porque salvar grava a linha inteira: sem isso, desfaria uma edição feita ao mesmo tempo
        cartoes.buscarTravando(compras.cartaoDe(compraId));
        Compra compra = compras.buscar(compraId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        compra.trocarCategoria(categoria);

        compraRepository.salvar(compra);
        return CompraDto.de(compra, categoria);
    }
}
