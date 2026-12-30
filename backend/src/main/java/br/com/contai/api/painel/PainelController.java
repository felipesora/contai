package br.com.contai.api.painel;

import br.com.contai.api.painel.dto.FaturaPrevistaResponse;
import br.com.contai.api.painel.dto.GastoDaCategoriaResponse;
import br.com.contai.api.painel.dto.MesResponse;
import br.com.contai.api.painel.dto.PossoComprarResponse;
import br.com.contai.api.painel.dto.SaldosResponse;
import br.com.contai.api.painel.dto.VencimentoResponse;
import br.com.contai.api.shared.dto.ValorMonetario;
import br.com.contai.application.painel.usecase.FaturasPrevistasUseCase;
import br.com.contai.application.painel.usecase.GastosPorCategoriaUseCase;
import br.com.contai.application.painel.usecase.MesesDoPainelUseCase;
import br.com.contai.application.painel.usecase.PossoComprarUseCase;
import br.com.contai.application.painel.usecase.ProximosVencimentosUseCase;
import br.com.contai.application.painel.usecase.SaldosDoPainelUseCase;
import br.com.contai.domain.painel.model.LimitesDaCompra;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.time.Year;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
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
    private final ProximosVencimentosUseCase vencimentos;
    private final FaturasPrevistasUseCase faturasPrevistas;
    private final PossoComprarUseCase possoComprar;

    public PainelController(
            SaldosDoPainelUseCase saldos,
            MesesDoPainelUseCase meses,
            GastosPorCategoriaUseCase gastosPorCategoria,
            ProximosVencimentosUseCase vencimentos,
            FaturasPrevistasUseCase faturasPrevistas,
            PossoComprarUseCase possoComprar) {
        this.saldos = saldos;
        this.meses = meses;
        this.gastosPorCategoria = gastosPorCategoria;
        this.vencimentos = vencimentos;
        this.faturasPrevistas = faturasPrevistas;
        this.possoComprar = possoComprar;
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

    /**
     * Recorrências e faturas atrasadas, das mais antigas para as mais novas, e depois as que vencem de hoje até daqui a
     * 30 dias, por data: {@code GET /api/painel/vencimentos}. Não depende do mês escolhido na tela.
     */
    @GetMapping("/vencimentos")
    public List<VencimentoResponse> vencimentos() {
        return vencimentos.executar().stream().map(VencimentoResponse::de).toList();
    }

    /**
     * Quanto a fatura atual de cada cartão ativo deve dar até fechar, com as recorrências ainda não confirmadas: {@code
     * GET /api/painel/faturas-previstas}. Quem mostra é a tela de Cartões. Sem item para o cartão com a fatura atual já
     * paga ou quitada.
     */
    @GetMapping("/faturas-previstas")
    public List<FaturaPrevistaResponse> faturasPrevistas() {
        return faturasPrevistas.executar().stream()
                .map(FaturaPrevistaResponse::de)
                .toList();
    }

    /**
     * Se uma compra cabe e como pagar (ADR 0031): {@code GET
     * /api/painel/posso-comprar?valor=2000.00&valorAVista=1900.00&parcelasMaximas=12&cartaoId=...}. Só {@code valor} é
     * obrigatório, e sem {@code cartaoId} só vem a opção à vista. Não grava nada. Formato inválido: 400. Valor zero,
     * preço à vista maior que o valor ou cartão arquivado: 422. Cartão de outro usuário: 404.
     */
    @GetMapping("/posso-comprar")
    public PossoComprarResponse possoComprar(
            @RequestParam @Pattern(regexp = ValorMonetario.PADRAO_SEM_SINAL, message = ValorMonetario.MENSAGEM)
                    String valor,
            @RequestParam(required = false)
                    @Pattern(regexp = ValorMonetario.PADRAO_SEM_SINAL, message = ValorMonetario.MENSAGEM)
                    String valorAVista,
            @RequestParam(defaultValue = "" + LimitesDaCompra.MAXIMO_DE_PARCELAS)
                    @Min(1)
                    @Max(LimitesDaCompra.MAXIMO_DE_PARCELAS)
                    int parcelasMaximas,
            @RequestParam(required = false) UUID cartaoId) {
        return PossoComprarResponse.de(possoComprar.executar(
                ValorMonetario.ler(valor),
                valorAVista == null ? null : ValorMonetario.ler(valorAVista),
                parcelasMaximas,
                cartaoId));
    }
}
