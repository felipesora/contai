package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.TipoCompra;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Não cria lançamento: a compra só mexe no saldo quando a fatura é paga (ADR 0027). */
@Service
@Transactional
public class CriarCompraUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CategoriasDoUsuario categorias;
    private final CompraRepository compraRepository;
    private final Calendario calendario;
    private final Clock clock;

    public CriarCompraUseCase(
            CartoesDoUsuario cartoes,
            ComprasDoUsuario compras,
            CategoriasDoUsuario categorias,
            CompraRepository compraRepository,
            Calendario calendario,
            Clock clock) {
        this.cartoes = cartoes;
        this.compras = compras;
        this.categorias = categorias;
        this.compraRepository = compraRepository;
        this.calendario = calendario;
        this.clock = clock;
    }

    /** {@code mesFatura} nulo: o app escolhe pela data. */
    public CompraDto executar(
            UUID cartaoId,
            TipoCompra tipo,
            BigDecimal valor,
            int parcelas,
            LocalDate data,
            String descricao,
            UUID categoriaId,
            YearMonth mesFatura) {
        Cartao cartao = cartoes.buscarAtivoTravando(cartaoId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        LocalDate hoje = calendario.hoje();
        Compra.exigirDataAteHoje(data, hoje);
        FaturasDoCartao faturas = compras.faturas(cartao);
        boolean escolhida = mesFatura != null;
        YearMonth daData = faturas.ciclo().faturaDe(data);
        YearMonth fatura = escolhida ? faturas.escolher(data, mesFatura, null) : daData;
        Compra compra =
                Compra.criar(cartao, tipo, valor, parcelas, data, descricao, categoria, fatura, escolhida, hoje, clock);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        faturas.exigirQueAceita(compra, doCartao);

        compraRepository.salvar(compra);
        return CompraDto.de(compra, categoria);
    }
}
