package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EditarCompraUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CategoriasDoUsuario categorias;
    private final CompraRepository compraRepository;
    private final Calendario calendario;

    public EditarCompraUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CategoriasDoUsuario categorias,
            CompraRepository compraRepository,
            Calendario calendario) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.categorias = categorias;
        this.compraRepository = compraRepository;
        this.calendario = calendario;
    }

    /**
     * {@code mesFatura} nulo volta a fatura para a da data, mesmo que a pessoa tenha escolhido outra antes.
     * {@code categoriaId} nulo tira a categoria.
     */
    public CompraDto executar(
            UUID compraId,
            BigDecimal valor,
            int parcelas,
            LocalDate data,
            String descricao,
            UUID categoriaId,
            YearMonth mesFatura) {
        Cartao cartao = cartoes.buscarAtivoTravando(compras.cartaoDe(compraId));
        Compra compra = compras.buscar(compraId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        LocalDate hoje = calendario.hoje();
        Compra.exigirDataAteHoje(data, hoje);
        FaturasDoCartao faturas = compras.faturas(cartao);
        boolean escolhida = mesFatura != null;
        YearMonth atual = data.equals(compra.getData()) ? compra.getPrimeiraFatura() : null;
        YearMonth daData = faturas.ciclo().faturaDe(data);
        YearMonth fatura = escolhida ? faturas.escolher(data, mesFatura, atual) : daData;

        // Antes e depois: 3 parcelas que viram 10 podem alcançar uma fatura que já foi paga
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        faturas.exigirQuePodeMudar(compra, doCartao);
        compra.editar(valor, parcelas, data, descricao, categoria, fatura, escolhida, hoje);
        faturas.exigirQueAceita(compra, doCartao);

        compraRepository.salvar(compra);
        return CompraDto.de(compra, categoria);
    }
}
