package br.com.contai.domain.conta.model;

import br.com.contai.domain.lancamento.model.Lancamento;
import br.com.contai.domain.lancamento.model.TipoLancamento;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class Conta {

    private static final int TAMANHO_MAXIMO_TEXTO = 100;

    private UUID id;
    private UUID userId;
    private String nome;
    private TipoConta tipo;
    private String instituicao;
    private String produto;
    private BigDecimal saldoInformado;
    private LocalDate dataReferencia;
    private boolean arquivada;
    private Instant criadoEm;

    private Conta() {}

    /**
     * {@code hoje} vem de quem chama, e não do {@code clock}, porque o relógio da aplicação é UTC: às 22h em
     * São Paulo já é o dia seguinte em UTC.
     */
    public static Conta criar(
            UUID userId,
            String nome,
            TipoConta tipo,
            String instituicao,
            String produto,
            BigDecimal saldoInformado,
            LocalDate hoje,
            Clock clock) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe o tipo da conta.");
        }
        Conta c = new Conta();
        c.id = UUID.randomUUID();
        c.userId = userId;
        c.nome = textoObrigatorio(nome, "Informe o nome da conta.");
        c.tipo = tipo;
        c.instituicao = textoOpcional(instituicao);
        c.produto = textoOpcional(produto);
        c.saldoInformado = Dinheiro.validar(saldoInformado);
        c.dataReferencia = hoje;
        c.criadoEm = Instant.now(clock);
        validarProduto(c.tipo, c.produto);
        return c;
    }

    public static Conta reconstituir(
            UUID id,
            UUID userId,
            String nome,
            TipoConta tipo,
            String instituicao,
            String produto,
            BigDecimal saldoInformado,
            LocalDate dataReferencia,
            boolean arquivada,
            Instant criadoEm) {
        Conta c = new Conta();
        c.id = id;
        c.userId = userId;
        c.nome = nome;
        c.tipo = tipo;
        c.instituicao = instituicao;
        c.produto = produto;
        c.saldoInformado = saldoInformado;
        c.dataReferencia = dataReferencia;
        c.arquivada = arquivada;
        c.criadoEm = criadoEm;
        return c;
    }

    /** Regra da ADR 0022: anterior à data de referência está incluído; no mesmo dia, vale a resposta do usuário. */
    public boolean incluiNoSaldoInformado(Lancamento lancamento) {
        if (lancamento.getTipo() == TipoLancamento.SALDO_INICIAL) {
            return false;
        }
        LocalDate data = lancamento.getData();
        if (data.isBefore(dataReferencia)) {
            return true;
        }
        if (data.isEqual(dataReferencia)) {
            return lancamento.isIncluidoNoSaldoInicial();
        }
        return false;
    }

    /** Valor do SALDO_INICIAL que faz a soma dos lançamentos bater com o saldo informado. */
    public BigDecimal calcularSaldoInicial(List<Lancamento> lancamentosDaConta) {
        BigDecimal incluidos = BigDecimal.ZERO;
        for (Lancamento lancamento : lancamentosDaConta) {
            if (!lancamento.getContaId().equals(id)) {
                throw new IllegalArgumentException("O lançamento " + lancamento.getId() + " não é da conta " + id);
            }
            if (incluiNoSaldoInformado(lancamento)) {
                incluidos = incluidos.add(lancamento.getValor());
            }
        }
        return saldoInformado.subtract(incluidos);
    }

    /**
     * O SALDO_INICIAL vem antes de todos os outros lançamentos (ADR 0022): fica no dia do lançamento mais antigo,
     * ou na data de referência, se nenhum for anterior a ela.
     */
    public LocalDate dataDoSaldoInicial(List<Lancamento> lancamentosDaConta) {
        LocalDate data = dataReferencia;
        for (Lancamento lancamento : lancamentosDaConta) {
            if (lancamento.getTipo() != TipoLancamento.SALDO_INICIAL
                    && lancamento.getData().isBefore(data)) {
                data = lancamento.getData();
            }
        }
        return data;
    }

    /** O tipo não muda: com lançamentos, trocar corrente por investimento mudaria o painel do passado. */
    public void editar(String nome, String instituicao, String produto) {
        exigirAtiva();
        String novoNome = textoObrigatorio(nome, "Informe o nome da conta.");
        String novaInstituicao = textoOpcional(instituicao);
        String novoProduto = textoOpcional(produto);
        validarProduto(tipo, novoProduto);
        this.nome = novoNome;
        this.instituicao = novaInstituicao;
        this.produto = novoProduto;
    }

    public void corrigirSaldoDeHoje(BigDecimal valor, LocalDate hoje) {
        exigirAtiva();
        if (hoje.isBefore(dataReferencia)) {
            throw new RegraDeNegocioException("A nova data de referência não pode ser anterior à atual.");
        }
        this.saldoInformado = Dinheiro.validar(valor);
        this.dataReferencia = hoje;
    }

    /**
     * Corrige quanto já estava aplicado no cadastro de um investimento (ADR 0030): muda o saldo informado só pela
     * diferença, e a data de referência fica. Movê-la para hoje faria as transferências já registradas contarem como
     * incluídas nesse valor.
     */
    public void corrigirAplicadoInicial(BigDecimal atual, BigDecimal novo) {
        exigirAtiva();
        if (tipo != TipoConta.INVESTIMENTO) {
            throw new IllegalStateException("Só investimento tem aplicado inicial.");
        }
        this.saldoInformado =
                Dinheiro.validar(saldoInformado.add(Dinheiro.validar(novo)).subtract(atual));
    }

    public void arquivar() {
        exigirAtiva();
        this.arquivada = true;
    }

    /** Volta para a lista e para o saldo disponível. O saldo segue calculado dos lançamentos (ADR 0022). */
    public void desarquivar() {
        if (!arquivada) {
            throw new RegraDeNegocioException("A conta já está ativa.");
        }
        this.arquivada = false;
    }

    private void exigirAtiva() {
        if (arquivada) {
            throw new RegraDeNegocioException("A conta está arquivada.");
        }
    }

    private static void validarProduto(TipoConta tipo, String produto) {
        if (tipo == TipoConta.INVESTIMENTO && produto == null) {
            throw new RegraDeNegocioException("Informe o produto do investimento (CDB, Tesouro, ações...).");
        }
        if (tipo != TipoConta.INVESTIMENTO && produto != null) {
            throw new RegraDeNegocioException("Só conta de investimento tem produto.");
        }
    }

    private static String textoObrigatorio(String texto, String mensagem) {
        String normalizado = textoOpcional(texto);
        if (normalizado == null) {
            throw new RegraDeNegocioException(mensagem);
        }
        return normalizado;
    }

    private static String textoOpcional(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String normalizado = texto.trim();
        if (normalizado.length() > TAMANHO_MAXIMO_TEXTO) {
            throw new RegraDeNegocioException("Use no máximo " + TAMANHO_MAXIMO_TEXTO + " caracteres.");
        }
        return normalizado;
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getNome() {
        return nome;
    }

    public TipoConta getTipo() {
        return tipo;
    }

    public String getInstituicao() {
        return instituicao;
    }

    public String getProduto() {
        return produto;
    }

    public BigDecimal getSaldoInformado() {
        return saldoInformado;
    }

    public LocalDate getDataReferencia() {
        return dataReferencia;
    }

    public boolean isArquivada() {
        return arquivada;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
