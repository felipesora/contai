package br.com.contai.api.fatura;

import br.com.contai.api.fatura.dto.ParceladasResponse;
import br.com.contai.application.fatura.usecase.ListarParceladasUseCase;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** As compras parceladas de um cartão que ainda faltam pagar, calculadas a partir das faturas (ADR 0027). */
@RestController
@RequestMapping("/api/cartoes/{cartaoId}/parceladas")
public class ParceladasController {

    private final ListarParceladasUseCase listar;

    public ParceladasController(ListarParceladasUseCase listar) {
        this.listar = listar;
    }

    /** Também de cartão arquivado. */
    @GetMapping
    public ParceladasResponse listar(@PathVariable UUID cartaoId) {
        return ParceladasResponse.de(listar.executar(cartaoId));
    }
}
