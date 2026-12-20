package br.com.contai.api.painel;

import br.com.contai.api.painel.dto.GastoDaCategoriaResponse;
import br.com.contai.api.painel.dto.MesResponse;
import br.com.contai.api.painel.dto.SaldosResponse;
import br.com.contai.application.painel.usecase.GastosPorCategoriaUseCase;
import br.com.contai.application.painel.usecase.MesesDoPainelUseCase;
import br.com.contai.application.painel.usecase.SaldosDoPainelUseCase;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Painel, a tela inicial (ADR 0028). Só lê e soma o que os outros módulos guardam, sem gravar nada. Uma rota por bloco
 * da tela: se uma falhar, o resto continua aparecendo.
 */
@RestController
@RequestMapping("/api/painel")
public class PainelController {

    private final SaldosDoPainelUseCase saldos;
    private final MesesDoPainelUseCase meses;
    private final GastosPorCategoriaUseCase gastosPorCategoria;

    public PainelController(
            SaldosDoPainelUseCase saldos, MesesDoPainelUseCase meses, GastosPorCategoriaUseCase gastosPorCategoria) {
        this.saldos = saldos;
        this.meses = meses;
        this.gastosPorCategoria = gastosPorCategoria;
    }

    /**
     * Os três cards do topo: {@code GET /api/painel/saldos?mes=2027-01}. Mês inválido: 400. Mais de 24 meses à frente:
     * 422.
     */
    @GetMapping("/saldos")
    public SaldosResponse saldos(@RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return SaldosResponse.de(saldos.executar(mes));
    }

    /**
     * Receitas, despesas e investimentos de cada mês, para as barras do mês e as linhas do ano: {@code GET
     * /api/painel/meses?ano=2027}. Sempre 12 itens. Ano inválido: 400.
     */
    @GetMapping("/meses")
    public List<MesResponse> meses(@RequestParam @Min(1900) @Max(9999) int ano) {
        return meses.executar(Year.of(ano)).stream().map(MesResponse::de).toList();
    }

    /**
     * Gasto de cada categoria no mês, já pago e ainda previsto, em valor positivo: {@code GET
     * /api/painel/gastos-por-categoria?mes=2027-01}. {@code categoria: null} é o "Sem categoria". Mês inválido: 400.
     * Mais de 24 meses à frente: 422.
     */
    @GetMapping("/gastos-por-categoria")
    public List<GastoDaCategoriaResponse> gastosPorCategoria(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM") YearMonth mes) {
        return gastosPorCategoria.executar(mes).stream()
                .map(GastoDaCategoriaResponse::de)
                .toList();
    }
}
