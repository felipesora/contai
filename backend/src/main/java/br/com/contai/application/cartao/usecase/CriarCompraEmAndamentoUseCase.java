package br.com.contai.application.cartao.usecase;

import br.com.contai.application.cartao.dto.CompraDto;
import br.com.contai.application.categoria.usecase.CategoriasDoUsuario;
import br.com.contai.application.shared.Calendario;
import br.com.contai.domain.cartao.model.Cartao;
import br.com.contai.domain.cartao.model.Compra;
import br.com.contai.domain.cartao.model.CompraEmAndamento;
import br.com.contai.domain.cartao.model.ParceladaInformada;
import br.com.contai.domain.cartao.repository.CompraRepository;
import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.fatura.model.FaturasDoCartao;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Cadastra, num cartão que já existe, o que falta de uma compra parcelada feita antes (ADR 0027). */
@Service
@Transactional
public class CriarCompraEmAndamentoUseCase {

    private final CartoesDoUsuario cartoes;
    private final ComprasDoUsuario compras;
    private final CategoriasDoUsuario categorias;
    private final CompraRepository compraRepository;
    private final Calendario calendario;
    private final Clock clock;

    public CriarCompraEmAndamentoUseCase(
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

    public CompraDto executar(UUID cartaoId, ParceladaInformada informada, String descricao, UUID categoriaId) {
        Cartao cartao = cartoes.buscarAtivoTravando(cartaoId);
        Categoria categoria = categorias.buscarOpcional(categoriaId);
        LocalDate hoje = calendario.hoje();
        FaturasDoCartao faturas = compras.faturas(cartao);
        CompraEmAndamento falta = informada.oQueFalta(faturas.ciclo().faturaDe(hoje));
        Compra compra = Compra.criarEmAndamento(cartao, falta, descricao, categoria, hoje, clock);
        List<Compra> doCartao = compraRepository.listarPorCartao(cartao.getId(), cartao.getUserId());
        faturas.exigirQueAceita(compra, doCartao);

        compraRepository.salvar(compra);
        return CompraDto.de(compra, categoria);
    }
}
