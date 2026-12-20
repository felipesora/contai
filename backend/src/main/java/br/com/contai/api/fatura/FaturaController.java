package br.com.contai.api.fatura;

import br.com.contai.api.cartao.dto.FaturaResumidaResponse;
import br.com.contai.api.fatura.dto.AjustarDatasDaFaturaRequest;
import br.com.contai.api.fatura.dto.FaturaResponse;
import br.com.contai.api.fatura.dto.PagarFaturaRequest;
import br.com.contai.api.lancamento.dto.LancamentoResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.fatura.usecase.AjustarDatasDaFaturaUseCase;
import br.com.contai.application.fatura.usecase.BuscarFaturaUseCase;
import br.com.contai.application.fatura.usecase.ListarFaturasUseCase;
import br.com.contai.application.fatura.usecase.PagarFaturaUseCase;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Faturas de um cartão (ADR 0027), calculadas a partir das compras. {@code mes} é o mês de referência ("2027-01");
 * antes da primeira fatura do cartão, 404.
 */
@RestController
@RequestMapping("/api/cartoes/{cartaoId}/faturas")
public class FaturaController {

    private final ListarFaturasUseCase listar;
    private final BuscarFaturaUseCase buscar;
    private final AjustarDatasDaFaturaUseCase ajustarDatas;
    private final PagarFaturaUseCase pagar;

    public FaturaController(
            ListarFaturasUseCase listar,
            BuscarFaturaUseCase buscar,
            AjustarDatasDaFaturaUseCase ajustarDatas,
            PagarFaturaUseCase pagar) {
        this.listar = listar;
        this.buscar = buscar;
        this.ajustarDatas = ajustarDatas;
        this.pagar = pagar;
    }

    /** Da primeira até a última com parcelas, e pelo menos até a aberta; sem os itens. */
    @GetMapping
    public List<FaturaResumidaResponse> listar(@PathVariable UUID cartaoId) {
        return listar.executar(cartaoId).stream()
                .map(FaturaResumidaResponse::de)
                .toList();
    }

    @GetMapping("/{mes}")
    public FaturaResponse buscar(
            @PathVariable UUID cartaoId, @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return FaturaResponse.de(buscar.executar(cartaoId, mes));
    }

    /** Só naquele mês. Fatura paga, cartão arquivado ou fechamento fora de ordem: 422. */
    @PutMapping("/{mes}/datas")
    public FaturaResponse ajustarDatas(
            @PathVariable UUID cartaoId,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes,
            @RequestBody AjustarDatasDaFaturaRequest request) {
        return FaturaResponse.de(ajustarDatas.executar(cartaoId, mes, request.fechamento(), request.vencimento()));
    }

    /**
     * Cria o lançamento que tira o dinheiro da conta. Só fatura fechada ou atrasada, e sempre pelo total. Para
     * desfazer, exclua o lançamento.
     */
    @PostMapping("/{mes}/pagar")
    @ResponseStatus(HttpStatus.CREATED)
    public LancamentoResponse pagar(
            @PathVariable UUID cartaoId,
            @PathVariable @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes,
            @Valid @RequestBody PagarFaturaRequest request) {
        return LancamentoResponse.de(pagar.executar(
                cartaoId,
                mes,
                request.data(),
                request.contaId(),
                ValorMonetario.ler(request.total()),
                request.incluido()));
    }
}
