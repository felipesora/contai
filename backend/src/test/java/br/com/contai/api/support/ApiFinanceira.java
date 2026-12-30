package br.com.contai.api.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import br.com.contai.api.support.SessoesDeTeste.UsuarioLogado;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Chamadas a {@code /api/contas}, {@code /api/investimentos}, {@code /api/lancamentos}, {@code /api/transferencias}, {@code /api/categorias},
 * {@code /api/recorrencias} (com os previstos) e {@code /api/cartoes} (com as compras) como um usuário logado. Os
 * métodos que devolvem id exigem sucesso; os que devolvem {@link MvcTestResult} deixam o teste conferir o status. Não é
 * bean, pelo mesmo motivo do {@link SessoesDeTeste}.
 */
public class ApiFinanceira {

    private final MockMvcTester mvc;

    public ApiFinanceira(MockMvcTester mvc) {
        this.mvc = mvc;
    }

    // ---------- contas ----------

    public MvcTestResult listarContas(UsuarioLogado quem) {
        return mvc.get().uri("/api/contas").cookie(quem.sessao().access()).exchange();
    }

    public MvcTestResult criarConta(UsuarioLogado quem, String nome, String saldoDeHoje) {
        return enviar(quem, mvc.post().uri("/api/contas"), """
                {"nome":"%s","tipo":"CORRENTE","instituicao":"Banco","saldoDeHoje":"%s"}""".formatted(nome, saldoDeHoje));
    }

    /** Conta corrente com o saldo de hoje informado; devolve o id. */
    public UUID conta(UsuarioLogado quem, String saldoDeHoje) {
        MvcTestResult resultado = criarConta(quem, "Conta " + UUID.randomUUID(), saldoDeHoje);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    public MvcTestResult editarConta(UsuarioLogado quem, UUID contaId, String nome) {
        return enviar(quem, mvc.put().uri("/api/contas/{id}", contaId), """
                {"nome":"%s","instituicao":"Outro banco"}""".formatted(nome));
    }

    public MvcTestResult corrigirSaldo(UsuarioLogado quem, UUID contaId, String saldoDeHoje) {
        return enviar(quem, mvc.put().uri("/api/contas/{id}/saldo-hoje", contaId), """
                {"saldoDeHoje":"%s"}""".formatted(saldoDeHoje));
    }

    public MvcTestResult lancamentosDeHoje(UsuarioLogado quem, UUID contaId) {
        return mvc.get()
                .uri("/api/contas/{id}/saldo-hoje", contaId)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult arquivarConta(UsuarioLogado quem, UUID contaId) {
        return mvc.post()
                .uri("/api/contas/{id}/arquivar", contaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult listarContasArquivadas(UsuarioLogado quem) {
        return mvc.get()
                .uri("/api/contas?arquivadas=true")
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult desarquivarConta(UsuarioLogado quem, UUID contaId) {
        return mvc.post()
                .uri("/api/contas/{id}/desarquivar", contaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult excluirConta(UsuarioLogado quem, UUID contaId) {
        return mvc.delete()
                .uri("/api/contas/{id}", contaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** O {@code saldoAtual} da conta na lista de contas ativas de quem pergunta. */
    public String saldoAtual(UsuarioLogado quem, UUID contaId) {
        MvcTestResult resultado = listarContas(quem);
        assertThat(resultado).hasStatusOk();
        return JsonPath.<java.util.List<String>>read(
                        corpo(resultado), "$[?(@.id == '%s')].saldoAtual".formatted(contaId))
                .getFirst();
    }

    // ---------- investimentos ----------

    public MvcTestResult listarInvestimentos(UsuarioLogado quem, boolean arquivados) {
        return mvc.get()
                .uri("/api/investimentos?arquivados={arquivados}", arquivados)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult detalharInvestimento(UsuarioLogado quem, UUID investimentoId) {
        return mvc.get()
                .uri("/api/investimentos/{id}", investimentoId)
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** Uma escrita em {@code /api/investimentos} + caminho; {@code json} nulo vai sem corpo. */
    public MvcTestResult escreverInvestimento(UsuarioLogado quem, HttpMethod metodo, String caminho, String json) {
        return enviar(quem, mvc.method(metodo).uri("/api/investimentos" + caminho), json == null ? "" : json);
    }

    /** Produto que já tinha esse valor aplicado; devolve o id. */
    public UUID contaDeInvestimento(UsuarioLogado quem, String nome, String aplicado) {
        MvcTestResult resultado = escreverInvestimento(quem, HttpMethod.POST, "", """
                {"nome":"%s","tipo":"CDB","instituicao":"Banco","jaAplicado":{"aplicado":"%s"}}""".formatted(nome, aplicado));
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    /** Aplicação que precisa dar certo; devolve o {@code transferenciaId}. */
    public UUID aplicar(UsuarioLogado quem, UUID contaId, UUID produtoId, String valor, LocalDate data) {
        return movimentar(quem, produtoId, "aplicacoes", contaId, valor, data);
    }

    /** Resgate que precisa dar certo; devolve o {@code transferenciaId}. */
    public UUID resgatar(UsuarioLogado quem, UUID produtoId, UUID contaId, String valor, LocalDate data) {
        return movimentar(quem, produtoId, "resgates", contaId, valor, data);
    }

    private UUID movimentar(
            UsuarioLogado quem, UUID produtoId, String rota, UUID contaId, String valor, LocalDate data) {
        MvcTestResult resultado = escreverInvestimento(
                quem, HttpMethod.POST, "/" + produtoId + "/" + rota, """
                {"contaId":"%s","valor":"%s","data":"%s","descricao":"Reserva"}""".formatted(contaId, valor, data));
        assertThat(resultado).hasStatus2xxSuccessful();
        return UUID.fromString(ler(resultado, "$.historico[0].transferenciaId"));
    }

    public void arquivarInvestimento(UsuarioLogado quem, UUID produtoId) {
        assertThat(escreverInvestimento(quem, HttpMethod.POST, "/" + produtoId + "/arquivar", null))
                .hasStatus2xxSuccessful();
    }

    // ---------- lançamentos ----------

    public MvcTestResult listarLancamentos(UsuarioLogado quem, UUID contaId, YearMonth mes) {
        return mvc.get()
                .uri("/api/lancamentos?contaId={contaId}&mes={mes}", contaId, mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** Lançamentos do mês de todas as contas. */
    public MvcTestResult lancamentosDoMes(UsuarioLogado quem, YearMonth mes) {
        return mvc.get()
                .uri("/api/lancamentos/do-mes?mes={mes}", mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult criarLancamento(
            UsuarioLogado quem, UUID contaId, String tipo, String valor, LocalDate data, String descricao) {
        return enviar(quem, mvc.post().uri("/api/lancamentos"), """
                {"contaId":"%s","tipo":"%s","valor":"%s","data":"%s","descricao":"%s"}""".formatted(contaId, tipo, valor, data, descricao));
    }

    /** Receita ou despesa com categoria; {@code categoriaId} nulo vai como null no JSON. */
    public MvcTestResult criarLancamento(
            UsuarioLogado quem,
            UUID contaId,
            String tipo,
            String valor,
            LocalDate data,
            String descricao,
            UUID categoriaId) {
        return enviar(quem, mvc.post().uri("/api/lancamentos"), """
                {"contaId":"%s","tipo":"%s","valor":"%s","data":"%s","descricao":"%s","categoriaId":%s}""".formatted(
                        contaId, tipo, valor, data, descricao, jsonOuNull(categoriaId)));
    }

    /** Lançamento com categoria que precisa dar certo; devolve o id. */
    public UUID lancamento(
            UsuarioLogado quem, UUID contaId, String tipo, String valor, LocalDate data, UUID categoriaId) {
        MvcTestResult resultado = criarLancamento(quem, contaId, tipo, valor, data, "Teste", categoriaId);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    /** Despesa de 10,00 na conta, na data dada; devolve o id do lançamento. */
    public UUID despesa(UsuarioLogado quem, UUID contaId, LocalDate data) {
        MvcTestResult resultado = criarLancamento(quem, contaId, "DESPESA", "-10.00", data, "Mercado");
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    public MvcTestResult editarLancamento(UsuarioLogado quem, UUID lancamentoId, String valor, LocalDate data) {
        return enviar(quem, mvc.put().uri("/api/lancamentos/{id}", lancamentoId), """
                {"valor":"%s","data":"%s","descricao":"Editado"}""".formatted(valor, data));
    }

    public MvcTestResult editarLancamento(
            UsuarioLogado quem, UUID lancamentoId, String valor, LocalDate data, UUID categoriaId) {
        return enviar(quem, mvc.put().uri("/api/lancamentos/{id}", lancamentoId), """
                {"valor":"%s","data":"%s","descricao":"Editado","categoriaId":%s}""".formatted(
                        valor, data, jsonOuNull(categoriaId)));
    }

    /** {@code PATCH /api/lancamentos/{id}/categoria}; {@code categoriaId} nulo vai como null no JSON. */
    public MvcTestResult trocarCategoria(UsuarioLogado quem, UUID lancamentoId, UUID categoriaId) {
        return trocarCategoria(quem, lancamentoId, """
                {"categoriaId":%s}""".formatted(jsonOuNull(categoriaId)));
    }

    /** Com o corpo exato, para testar o campo ausente ({@code {}}). */
    public MvcTestResult trocarCategoria(UsuarioLogado quem, UUID lancamentoId, String json) {
        return enviar(quem, mvc.patch().uri("/api/lancamentos/{id}/categoria", lancamentoId), json);
    }

    /** Como o {@link #trocarCategoria}, mas sem o token CSRF. */
    public MvcTestResult trocarCategoriaSemCsrf(UsuarioLogado quem, UUID lancamentoId, UUID categoriaId) {
        return mvc.patch()
                .uri("/api/lancamentos/{id}/categoria", lancamentoId)
                .cookie(quem.sessao().access())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"categoriaId":%s}""".formatted(jsonOuNull(categoriaId)))
                .exchange();
    }

    public MvcTestResult excluirLancamento(UsuarioLogado quem, UUID lancamentoId) {
        return mvc.delete()
                .uri("/api/lancamentos/{id}", lancamentoId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- transferências ----------

    public MvcTestResult criarTransferencia(
            UsuarioLogado quem, UUID origem, UUID destino, String valor, LocalDate data) {
        return enviar(quem, mvc.post().uri("/api/transferencias"), """
                {"contaOrigemId":"%s","contaDestinoId":"%s","valor":"%s","data":"%s","descricao":"Reserva"}""".formatted(origem, destino, valor, data));
    }

    /** Com a resposta de "já estava no saldo?" de cada conta. */
    public MvcTestResult criarTransferencia(
            UsuarioLogado quem,
            UUID origem,
            UUID destino,
            String valor,
            LocalDate data,
            boolean incluidoNaOrigem,
            boolean incluidoNoDestino) {
        return enviar(quem, mvc.post().uri("/api/transferencias"), """
                {"contaOrigemId":"%s","contaDestinoId":"%s","valor":"%s","data":"%s",
                 "incluidoNoSaldoDaOrigem":%s,"incluidoNoSaldoDoDestino":%s}""".formatted(
                        origem, destino, valor, data, incluidoNaOrigem, incluidoNoDestino));
    }

    /** Transferência que precisa dar certo; devolve o {@code transferenciaId}. */
    public UUID transferencia(UsuarioLogado quem, UUID origem, UUID destino, String valor, LocalDate data) {
        MvcTestResult resultado = criarTransferencia(quem, origem, destino, valor, data);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.transferenciaId"));
    }

    public MvcTestResult editarTransferencia(UsuarioLogado quem, UUID transferenciaId, String valor, LocalDate data) {
        return enviar(quem, mvc.put().uri("/api/transferencias/{id}", transferenciaId), """
                {"valor":"%s","data":"%s","descricao":"Editada"}""".formatted(valor, data));
    }

    public MvcTestResult editarTransferencia(
            UsuarioLogado quem,
            UUID transferenciaId,
            String valor,
            LocalDate data,
            boolean incluidoNaOrigem,
            boolean incluidoNoDestino) {
        return enviar(quem, mvc.put().uri("/api/transferencias/{id}", transferenciaId), """
                {"valor":"%s","data":"%s","incluidoNoSaldoDaOrigem":%s,"incluidoNoSaldoDoDestino":%s}""".formatted(
                        valor, data, incluidoNaOrigem, incluidoNoDestino));
    }

    public MvcTestResult excluirTransferencia(UsuarioLogado quem, UUID transferenciaId) {
        return mvc.delete()
                .uri("/api/transferencias/{id}", transferenciaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- categorias ----------

    public MvcTestResult listarCategorias(UsuarioLogado quem) {
        return mvc.get().uri("/api/categorias").cookie(quem.sessao().access()).exchange();
    }

    public MvcTestResult listarCategoriasArquivadas(UsuarioLogado quem) {
        return mvc.get()
                .uri("/api/categorias?arquivadas=true")
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult criarCategoria(UsuarioLogado quem, String nome, String tipo) {
        return enviar(quem, mvc.post().uri("/api/categorias"), """
                {"nome":"%s","tipo":"%s"}""".formatted(nome, tipo));
    }

    /** Categoria que precisa ser criada; devolve o id. */
    public UUID categoria(UsuarioLogado quem, String nome, String tipo) {
        MvcTestResult resultado = criarCategoria(quem, nome, tipo);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    public MvcTestResult renomearCategoria(UsuarioLogado quem, UUID categoriaId, String nome) {
        return enviar(quem, mvc.put().uri("/api/categorias/{id}", categoriaId), """
                {"nome":"%s"}""".formatted(nome));
    }

    public MvcTestResult arquivarCategoria(UsuarioLogado quem, UUID categoriaId) {
        return mvc.post()
                .uri("/api/categorias/{id}/arquivar", categoriaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult desarquivarCategoria(UsuarioLogado quem, UUID categoriaId) {
        return mvc.post()
                .uri("/api/categorias/{id}/desarquivar", categoriaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult excluirCategoria(UsuarioLogado quem, UUID categoriaId) {
        return mvc.delete()
                .uri("/api/categorias/{id}", categoriaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult totaisDoMes(UsuarioLogado quem, YearMonth mes) {
        return mvc.get()
                .uri("/api/categorias/totais?mes={mes}", mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** Id da categoria ativa com esse nome e tipo, por exemplo uma da lista inicial (ADR 0024). */
    public UUID categoriaChamada(UsuarioLogado quem, String nome, String tipo) {
        MvcTestResult resultado = listarCategorias(quem);
        assertThat(resultado).hasStatusOk();
        java.util.List<String> ids =
                JsonPath.read(corpo(resultado), "$[?(@.nome == '%s' && @.tipo == '%s')].id".formatted(nome, tipo));
        assertThat(ids).hasSize(1);
        return UUID.fromString(ids.getFirst());
    }

    // ---------- recorrências ----------

    public MvcTestResult listarRecorrencias(UsuarioLogado quem) {
        return mvc.get().uri("/api/recorrencias").cookie(quem.sessao().access()).exchange();
    }

    public MvcTestResult listarRecorrenciasEncerradas(UsuarioLogado quem) {
        return mvc.get()
                .uri("/api/recorrencias?encerradas=true")
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult criarRecorrencia(UsuarioLogado quem, String json) {
        return enviar(quem, mvc.post().uri("/api/recorrencias"), json);
    }

    /**
     * Salário mensal de 4.000 no 5º dia útil, começando em {@code inicio}; {@code categoriaId} nulo vai como null no
     * JSON.
     */
    public MvcTestResult criarSalario(UsuarioLogado quem, UUID contaId, UUID categoriaId, YearMonth inicio) {
        return criarRecorrencia(quem, """
                {"nome":"Salário","tipo":"RECEITA","valor":"4000.00","contaId":"%s","categoriaId":%s,
                 "frequencia":"MENSAL","regra":{"tipo":"DIA_UTIL","numero":5},"inicio":"%s"}""".formatted(contaId, jsonOuNull(categoriaId), inicio));
    }

    /** Salário que precisa ser criado; devolve o id. */
    public UUID salario(UsuarioLogado quem, UUID contaId, UUID categoriaId, YearMonth inicio) {
        MvcTestResult resultado = criarSalario(quem, contaId, categoriaId, inicio);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult editarRecorrencia(UsuarioLogado quem, UUID recorrenciaId, String json) {
        return enviar(quem, mvc.put().uri("/api/recorrencias/{id}", recorrenciaId), json);
    }

    /** Muda o valor do salário para 4.500 e a regra para o último dia, na conta e categoria dadas. */
    public MvcTestResult editarSalario(UsuarioLogado quem, UUID recorrenciaId, UUID contaId, UUID categoriaId) {
        return editarRecorrencia(quem, recorrenciaId, """
                {"nome":"Salário novo","valor":"4500.00","contaId":"%s","categoriaId":%s,
                 "regra":{"tipo":"ULTIMO_DIA","numero":null}}""".formatted(contaId, jsonOuNull(categoriaId)));
    }

    // ---------- painel ----------

    /** Com o {@code mes} como texto, para testar o formato. */
    public MvcTestResult saldosDoPainel(UsuarioLogado quem, String mes) {
        return mvc.get()
                .uri("/api/painel/saldos?mes={mes}", mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult gastosPorCategoria(UsuarioLogado quem, String mes) {
        return mvc.get()
                .uri("/api/painel/gastos-por-categoria?mes={mes}", mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult vencimentos(UsuarioLogado quem) {
        return mvc.get()
                .uri("/api/painel/vencimentos")
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult faturasPrevistas(UsuarioLogado quem) {
        return mvc.get()
                .uri("/api/painel/faturas-previstas")
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** {@code parametros} como na URL, para testar cada um. */
    public MvcTestResult possoComprar(UsuarioLogado quem, String parametros) {
        return mvc.get()
                .uri("/api/painel/posso-comprar?" + parametros)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult mesesDoPainel(UsuarioLogado quem, String ano) {
        return mvc.get()
                .uri("/api/painel/meses?ano={ano}", ano)
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- previstos ----------

    public MvcTestResult previstos(UsuarioLogado quem, YearMonth mes) {
        return previstos(quem, mes.toString());
    }

    /** Com o {@code mes} como texto, para testar o formato. */
    public MvcTestResult previstos(UsuarioLogado quem, String mes) {
        return mvc.get()
                .uri("/api/recorrencias/previstos?mes={mes}", mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult pular(UsuarioLogado quem, UUID recorrenciaId, YearMonth mesReferencia) {
        return mvc.post()
                .uri("/api/recorrencias/{id}/previstos/{mes}/pular", recorrenciaId, mesReferencia)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult desfazerPulo(UsuarioLogado quem, UUID recorrenciaId, YearMonth mesReferencia) {
        return mvc.post()
                .uri("/api/recorrencias/{id}/previstos/{mes}/desfazer-pulo", recorrenciaId, mesReferencia)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** {@code data} nula vai como null no JSON e volta o mês para a regra. */
    public MvcTestResult ajustarData(UsuarioLogado quem, UUID recorrenciaId, YearMonth mesReferencia, LocalDate data) {
        return enviar(
                quem,
                mvc.put().uri("/api/recorrencias/{id}/previstos/{mes}/data", recorrenciaId, mesReferencia),
                """
                {"data":%s}""".formatted(data == null ? "null" : "\"" + data + "\""));
    }

    /** Netflix mensal de 40,00 no dia 15, no cartão, começando em {@code inicio}. */
    public MvcTestResult criarNetflix(UsuarioLogado quem, UUID cartaoId, YearMonth inicio) {
        return criarRecorrencia(quem, """
                {"nome":"Netflix","tipo":"DESPESA","valor":"-40.00","cartaoId":"%s","frequencia":"MENSAL",
                 "regra":{"tipo":"DIA_FIXO","numero":15},"inicio":"%s"}""".formatted(cartaoId, inicio));
    }

    /** Netflix que precisa ser criada; devolve o id. */
    public UUID netflix(UsuarioLogado quem, UUID cartaoId, YearMonth inicio) {
        MvcTestResult resultado = criarNetflix(quem, cartaoId, inicio);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult confirmar(UsuarioLogado quem, UUID recorrenciaId, YearMonth mesReferencia, String json) {
        return enviar(
                quem,
                mvc.post().uri("/api/recorrencias/{id}/previstos/{mes}/confirmar", recorrenciaId, mesReferencia),
                json);
    }

    public MvcTestResult confirmarNoCartao(
            UsuarioLogado quem,
            UUID recorrenciaId,
            YearMonth mesReferencia,
            String valor,
            LocalDate data,
            UUID cartaoId) {
        return confirmar(quem, recorrenciaId, mesReferencia, """
                {"valor":"%s","data":"%s","cartaoId":"%s"}""".formatted(valor, data, cartaoId));
    }

    public MvcTestResult confirmar(
            UsuarioLogado quem,
            UUID recorrenciaId,
            YearMonth mesReferencia,
            String valor,
            LocalDate data,
            UUID contaId,
            boolean incluidoNoSaldoInicial) {
        return enviar(
                quem,
                mvc.post().uri("/api/recorrencias/{id}/previstos/{mes}/confirmar", recorrenciaId, mesReferencia),
                """
                {"valor":"%s","data":"%s","contaId":"%s","incluidoNoSaldoInicial":%s}""".formatted(valor, data, contaId, incluidoNoSaldoInicial));
    }

    /** Confirmação que precisa dar certo, fora do saldo informado; devolve o id do lançamento. */
    public UUID confirmado(
            UsuarioLogado quem,
            UUID recorrenciaId,
            YearMonth mesReferencia,
            String valor,
            LocalDate data,
            UUID contaId) {
        MvcTestResult resultado = confirmar(quem, recorrenciaId, mesReferencia, valor, data, contaId, false);
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.lancamento.id"));
    }

    public MvcTestResult encerrar(UsuarioLogado quem, UUID recorrenciaId, YearMonth ultimoMes) {
        return enviar(quem, mvc.post().uri("/api/recorrencias/{id}/encerrar", recorrenciaId), """
                {"ultimoMes":"%s"}""".formatted(ultimoMes));
    }

    public MvcTestResult excluirRecorrencia(UsuarioLogado quem, UUID recorrenciaId) {
        return mvc.delete()
                .uri("/api/recorrencias/{id}", recorrenciaId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- cartões ----------

    public MvcTestResult listarCartoes(UsuarioLogado quem) {
        return mvc.get().uri("/api/cartoes").cookie(quem.sessao().access()).exchange();
    }

    public MvcTestResult listarCartoesArquivados(UsuarioLogado quem) {
        return mvc.get()
                .uri("/api/cartoes?arquivados=true")
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** {@code parametros} como na URL, para testar cada um. */
    public MvcTestResult datasDoCartao(UsuarioLogado quem, String parametros) {
        return mvc.get()
                .uri("/api/cartoes/datas?" + parametros)
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult criarCartao(UsuarioLogado quem, String json) {
        return enviar(quem, mvc.post().uri("/api/cartoes"), json);
    }

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult editarCartao(UsuarioLogado quem, UUID cartaoId, String json) {
        return enviar(quem, mvc.put().uri("/api/cartoes/{id}", cartaoId), json);
    }

    /** Cartão que fecha 5 e vence 10, sem limite, que precisa ser criado; devolve o id. */
    public UUID cartao(UsuarioLogado quem, String nome, UUID contaId) {
        MvcTestResult resultado = criarCartao(quem, cartaoJson(nome, contaId));
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    public static String cartaoJson(String nome, UUID contaId) {
        return """
                {"nome":"%s","contaId":"%s","fechamento":{"tipo":"DIA_FIXO","numero":5},
                 "vencimento":{"tipo":"DIA_FIXO","numero":10}}""".formatted(nome, contaId);
    }

    public MvcTestResult arquivarCartao(UsuarioLogado quem, UUID cartaoId) {
        return mvc.post()
                .uri("/api/cartoes/{id}/arquivar", cartaoId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult desarquivarCartao(UsuarioLogado quem, UUID cartaoId) {
        return mvc.post()
                .uri("/api/cartoes/{id}/desarquivar", cartaoId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult excluirCartao(UsuarioLogado quem, UUID cartaoId) {
        return mvc.delete()
                .uri("/api/cartoes/{id}", cartaoId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- compras no cartão ----------

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult criarCompra(UsuarioLogado quem, UUID cartaoId, String json) {
        return enviar(quem, mvc.post().uri("/api/cartoes/{id}/compras", cartaoId), json);
    }

    /** Com o corpo exato, para testar cada campo. */
    public MvcTestResult criarCompraEmAndamento(UsuarioLogado quem, UUID cartaoId, String json) {
        return enviar(quem, mvc.post().uri("/api/cartoes/{id}/compras/em-andamento", cartaoId), json);
    }

    /** Geladeira de 1.000,00 em 10 vezes, com 5 pagas. Serve para a tela avulsa e para o cadastro do cartão. */
    public static String emAndamentoJson(YearMonth faturaAtual, boolean faturaAtualIncluida) {
        return """
                {"descricao":"Geladeira","valorTotal":"-1000.00","parcelas":10,"pagas":5,
                 "faturaAtualIncluida":%s,"faturaAtual":"%s"}""".formatted(faturaAtualIncluida, faturaAtual);
    }

    /** Compra de 300,00 sem categoria, que precisa ser criada; devolve o id. */
    public UUID compra(UsuarioLogado quem, UUID cartaoId, int parcelas, LocalDate data) {
        MvcTestResult resultado = criarCompra(quem, cartaoId, compraJson(parcelas, data, null));
        assertThat(resultado).hasStatus(201);
        return UUID.fromString(ler(resultado, "$.id"));
    }

    /** Serve para criar e para editar, que ignora o tipo; {@code categoriaId} nulo vai como null no JSON. */
    public static String compraJson(int parcelas, LocalDate data, UUID categoriaId) {
        String categoria = jsonOuNull(categoriaId);
        return """
                {"tipo":"COMPRA","valor":"-300.00","parcelas":%d,"data":"%s","descricao":"Tênis",
                 "categoriaId":%s}""".formatted(parcelas, data, categoria);
    }

    public MvcTestResult editarCompra(UsuarioLogado quem, UUID compraId, String json) {
        return enviar(quem, mvc.put().uri("/api/compras/{id}", compraId), json);
    }

    public MvcTestResult trocarCategoriaDaCompra(UsuarioLogado quem, UUID compraId, UUID categoriaId) {
        String json = "{\"categoriaId\":" + jsonOuNull(categoriaId) + "}";
        return enviar(quem, mvc.patch().uri("/api/compras/{id}/categoria", compraId), json);
    }

    public MvcTestResult excluirCompra(UsuarioLogado quem, UUID compraId) {
        return mvc.delete()
                .uri("/api/compras/{id}", compraId)
                .with(csrf())
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult faturaDaCompra(UsuarioLogado quem, UUID cartaoId, LocalDate data) {
        return mvc.get()
                .uri("/api/cartoes/{id}/fatura-da-compra?data={data}", cartaoId, data)
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- faturas ----------

    public MvcTestResult listarFaturas(UsuarioLogado quem, UUID cartaoId) {
        return mvc.get()
                .uri("/api/cartoes/{id}/faturas", cartaoId)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult parceladas(UsuarioLogado quem, UUID cartaoId) {
        return mvc.get()
                .uri("/api/cartoes/{id}/parceladas", cartaoId)
                .cookie(quem.sessao().access())
                .exchange();
    }

    public MvcTestResult fatura(UsuarioLogado quem, UUID cartaoId, YearMonth mes) {
        return mvc.get()
                .uri("/api/cartoes/{id}/faturas/{mes}", cartaoId, mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    /** {@code fechamento} nulo vai como null no JSON e volta para a regra; o vencimento fica sempre na regra. */
    public MvcTestResult ajustarFechamento(UsuarioLogado quem, UUID cartaoId, YearMonth mes, LocalDate fechamento) {
        String data = fechamento == null ? "null" : "\"" + fechamento + "\"";
        String json = "{\"fechamento\":" + data + ",\"vencimento\":null}";
        return enviar(quem, mvc.put().uri("/api/cartoes/{id}/faturas/{mes}/datas", cartaoId, mes), json);
    }

    public MvcTestResult pagarFatura(
            UsuarioLogado quem, UUID cartaoId, YearMonth mes, LocalDate data, UUID contaId, String total) {
        return pagarFatura(quem, cartaoId, mes, data, contaId, total, false);
    }

    public MvcTestResult pagarFatura(
            UsuarioLogado quem,
            UUID cartaoId,
            YearMonth mes,
            LocalDate data,
            UUID contaId,
            String total,
            boolean incluidoNoSaldoInicial) {
        String json = """
                {"data":"%s","contaId":"%s","total":"%s","incluidoNoSaldoInicial":%s}""".formatted(data, contaId, total, incluidoNoSaldoInicial);
        return enviar(quem, mvc.post().uri("/api/cartoes/{id}/faturas/{mes}/pagar", cartaoId, mes), json);
    }

    public MvcTestResult comprasPagas(UsuarioLogado quem, YearMonth mes) {
        return mvc.get()
                .uri("/api/cartoes/compras-pagas?mes={mes}", mes)
                .cookie(quem.sessao().access())
                .exchange();
    }

    // ---------- utilitários ----------

    public static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    public static String ler(MvcTestResult resultado, String caminho) {
        return JsonPath.read(corpo(resultado), caminho);
    }

    private static String jsonOuNull(UUID id) {
        return id == null ? "null" : "\"" + id + "\"";
    }

    private MvcTestResult enviar(UsuarioLogado quem, MockMvcTester.MockMvcRequestBuilder requisicao, String json) {
        return requisicao
                .with(csrf())
                .cookie(quem.sessao().access())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
                .exchange();
    }
}
