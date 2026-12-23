package br.com.contai.api.cartao;

import br.com.contai.api.cartao.dto.CompraPagaResponse;
import br.com.contai.api.cartao.dto.CompraResponse;
import br.com.contai.api.cartao.dto.CriarCompraEmAndamentoRequest;
import br.com.contai.api.cartao.dto.CriarCompraRequest;
import br.com.contai.api.cartao.dto.EditarCompraRequest;
import br.com.contai.api.cartao.dto.FaturaDaCompraResponse;
import br.com.contai.api.cartao.dto.TrocarCategoriaDaCompraRequest;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.cartao.usecase.CriarCompraEmAndamentoUseCase;
import br.com.contai.application.cartao.usecase.CriarCompraUseCase;
import br.com.contai.application.cartao.usecase.EditarCompraUseCase;
import br.com.contai.application.cartao.usecase.ExcluirCompraUseCase;
import br.com.contai.application.cartao.usecase.FaturaDaCompraUseCase;
import br.com.contai.application.cartao.usecase.TrocarCategoriaDaCompraUseCase;
import br.com.contai.application.fatura.usecase.ListarComprasPagasUseCase;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Compras e estornos no cartão (ADR 0027). Não mexem no saldo. Criar, editar ou excluir responde 422 se alguma parcela
 * está em fatura paga ou se o cartão está arquivado; só a categoria muda sempre.
 */
@RestController
@RequestMapping("/api")
public class CompraController {

    private final CriarCompraUseCase criar;
    private final CriarCompraEmAndamentoUseCase criarEmAndamento;
    private final EditarCompraUseCase editar;
    private final ExcluirCompraUseCase excluir;
    private final TrocarCategoriaDaCompraUseCase trocarCategoria;
    private final FaturaDaCompraUseCase faturaDaCompra;
    private final ListarComprasPagasUseCase comprasPagas;

    public CompraController(
            CriarCompraUseCase criar,
            CriarCompraEmAndamentoUseCase criarEmAndamento,
            EditarCompraUseCase editar,
            ExcluirCompraUseCase excluir,
            TrocarCategoriaDaCompraUseCase trocarCategoria,
            FaturaDaCompraUseCase faturaDaCompra,
            ListarComprasPagasUseCase comprasPagas) {
        this.criar = criar;
        this.criarEmAndamento = criarEmAndamento;
        this.editar = editar;
        this.excluir = excluir;
        this.trocarCategoria = trocarCategoria;
        this.faturaDaCompra = faturaDaCompra;
        this.comprasPagas = comprasPagas;
    }

    /** Em que fatura cai uma compra feita em {@code data}, e quais a pessoa pode escolher. Não grava nada. */
    @GetMapping("/cartoes/{cartaoId}/fatura-da-compra")
    public FaturaDaCompraResponse faturaDaCompra(
            @PathVariable UUID cartaoId, @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") LocalDate data) {
        return FaturaDaCompraResponse.de(faturaDaCompra.executar(cartaoId, data));
    }

    /**
     * As compras do cartão que contam no mês: as das faturas pagas nele, pela data do pagamento, e não pelo mês da
     * fatura. Cada parcela conta na fatura dela.
     */
    @GetMapping("/cartoes/compras-pagas")
    public List<CompraPagaResponse> comprasPagas(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return comprasPagas.executar(mes).stream().map(CompraPagaResponse::de).toList();
    }

    @PostMapping("/cartoes/{cartaoId}/compras")
    @ResponseStatus(HttpStatus.CREATED)
    public CompraResponse criar(@PathVariable UUID cartaoId, @Valid @RequestBody CriarCompraRequest request) {
        return CompraResponse.de(criar.executar(
                cartaoId,
                request.tipo(),
                ValorMonetario.ler(request.valor()),
                request.parcelas(),
                request.data(),
                request.descricao(),
                request.categoriaId(),
                request.mesFatura()));
    }

    /**
     * O que falta de uma compra parcelada feita antes de entrar no app: a pessoa informa a compra inteira, e o app
     * calcula quais parcelas criar.
     */
    @PostMapping("/cartoes/{cartaoId}/compras/em-andamento")
    @ResponseStatus(HttpStatus.CREATED)
    public CompraResponse criarEmAndamento(
            @PathVariable UUID cartaoId, @Valid @RequestBody CriarCompraEmAndamentoRequest request) {
        return CompraResponse.de(
                criarEmAndamento.executar(cartaoId, request.informada(), request.descricao(), request.categoriaId()));
    }

    @PutMapping("/compras/{id}")
    public CompraResponse editar(@PathVariable UUID id, @Valid @RequestBody EditarCompraRequest request) {
        return CompraResponse.de(editar.executar(
                id,
                ValorMonetario.ler(request.valor()),
                request.parcelas(),
                request.data(),
                request.descricao(),
                request.categoriaId(),
                request.mesFatura()));
    }

    @PatchMapping("/compras/{id}/categoria")
    public CompraResponse trocarCategoria(@PathVariable UUID id, @RequestBody TrocarCategoriaDaCompraRequest request) {
        return CompraResponse.de(trocarCategoria.executar(id, request.categoriaId()));
    }

    /** Com todas as parcelas. */
    @DeleteMapping("/compras/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        excluir.executar(id);
    }
}
