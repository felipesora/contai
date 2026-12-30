package br.com.contai.domain.cartao.model;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.categoria.model.TipoCategoria;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Compra ou estorno no cartão (ADR 0027). Não mexe no saldo. A parcelada é uma compra só: guarda o valor total, e cada
 * parcela é calculada.
 */
public class Compra {

    /** A do valor que o cartão já tinha na fatura quando foi cadastrado. */
    public static final String DESCRICAO_DO_VALOR_INICIAL = "Valor inicial da fatura";

    static final int MAXIMO_DE_PARCELAS = 48;
    private static final int TAMANHO_MAXIMO_DESCRICAO = 255;

    private UUID id;
    private UUID userId;
    private UUID cartaoId;
    private TipoCompra tipo;
    private BigDecimal valor;
    private int parcelas;
    private int parcelasAnteriores;
    private LocalDate data;
    private String descricao;
    private UUID categoriaId;
    private YearMonth primeiraFatura;
    private boolean faturaEscolhida;
    private Instant criadoEm;

    private Compra() {}

    /**
     * Não confere se a fatura aceita a compra: isso é de {@code FaturasDoCartao}, que sabe quais já foram pagas.
     * {@code categoria} é opcional, e quem chama já conferiu que ela é do usuário. {@code hoje} vem de quem chama, e
     * não do {@code clock}, porque o relógio da aplicação é UTC.
     *
     * @param faturaEscolhida se a pessoa escolheu a fatura: o app não a recalcula quando as datas do cartão mudam
     */
    public static Compra criar(
            Cartao cartao,
            TipoCompra tipo,
            BigDecimal valor,
            int parcelas,
            LocalDate data,
            String descricao,
            Categoria categoria,
            YearMonth primeiraFatura,
            boolean faturaEscolhida,
            LocalDate hoje,
            Clock clock) {
        return nova(
                cartao,
                tipo,
                valor,
                parcelas,
                data,
                descricao,
                categoria,
                null,
                primeiraFatura,
                faturaEscolhida,
                hoje,
                clock);
    }

    /**
     * Confirmação de um previsto: as mesmas regras do {@link #criar}, sempre à vista e na fatura da data. A categoria é
     * a da recorrência, e por isso vale mesmo arquivada depois do cadastro.
     */
    public static Compra criarPelaRecorrencia(
            Cartao cartao,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Categoria categoria,
            YearMonth fatura,
            LocalDate hoje,
            Clock clock) {
        UUID emUso = categoria == null ? null : categoria.getId();
        TipoCompra tipo = TipoCompra.COMPRA;
        return nova(cartao, tipo, valor, 1, data, descricao, categoria, emUso, fatura, false, hoje, clock);
    }

    /**
     * O que falta de uma compra parcelada feita antes de entrar no app. A fatura fica como escolhida pela pessoa, porque
     * a data de hoje não diz nada sobre ela.
     */
    public static Compra criarEmAndamento(
            Cartao cartao,
            CompraEmAndamento falta,
            String descricao,
            Categoria categoria,
            LocalDate hoje,
            Clock clock) {
        Compra c = nova(
                cartao,
                TipoCompra.COMPRA,
                falta.valor(),
                falta.parcelas(),
                hoje,
                descricao,
                categoria,
                null,
                falta.primeiraFatura(),
                true,
                hoje,
                clock);
        c.parcelasAnteriores = falta.parcelasAnteriores();
        return c;
    }

    private static Compra nova(
            Cartao cartao,
            TipoCompra tipo,
            BigDecimal valor,
            int parcelas,
            LocalDate data,
            String descricao,
            Categoria categoria,
            UUID categoriaEmUso,
            YearMonth primeiraFatura,
            boolean faturaEscolhida,
            LocalDate hoje,
            Clock clock) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe se é compra ou estorno.");
        }
        Compra c = new Compra();
        c.id = UUID.randomUUID();
        c.userId = cartao.getUserId();
        c.cartaoId = cartao.getId();
        c.tipo = tipo;
        c.valor = validarValor(tipo, valor);
        c.parcelas = validarParcelas(tipo, parcelas, c.valor);
        c.data = exigirDataAteHoje(data, hoje);
        c.descricao = normalizarDescricao(descricao);
        c.categoriaId = validarCategoria(categoria, categoriaEmUso);
        c.primeiraFatura = exigirFatura(primeiraFatura);
        c.faturaEscolhida = faturaEscolhida;
        c.criadoEm = Instant.now(clock);
        return c;
    }

    public static Compra reconstituir(
            UUID id,
            UUID userId,
            UUID cartaoId,
            TipoCompra tipo,
            BigDecimal valor,
            int parcelas,
            int parcelasAnteriores,
            LocalDate data,
            String descricao,
            UUID categoriaId,
            YearMonth primeiraFatura,
            boolean faturaEscolhida,
            Instant criadoEm) {
        Compra c = new Compra();
        c.id = id;
        c.userId = userId;
        c.cartaoId = cartaoId;
        c.tipo = tipo;
        c.valor = valor;
        c.parcelas = parcelas;
        c.parcelasAnteriores = parcelasAnteriores;
        c.data = data;
        c.descricao = descricao;
        c.categoriaId = categoriaId;
        c.primeiraFatura = primeiraFatura;
        c.faturaEscolhida = faturaEscolhida;
        c.criadoEm = criadoEm;
        return c;
    }

    /**
     * O tipo e as parcelas anteriores não mudam. {@code categoria} nula tira a categoria; a atual é aceita mesmo
     * arquivada.
     */
    public void editar(
            BigDecimal valor,
            int parcelas,
            LocalDate data,
            String descricao,
            Categoria categoria,
            YearMonth primeiraFatura,
            boolean faturaEscolhida,
            LocalDate hoje) {
        BigDecimal novoValor = validarValor(tipo, valor);
        int novasParcelas = validarParcelas(tipo, parcelas, novoValor);
        if (novasParcelas + parcelasAnteriores > MAXIMO_DE_PARCELAS) {
            throw new RegraDeNegocioException("Contando as " + parcelasAnteriores
                    + " anteriores, a compra pode ter no máximo " + MAXIMO_DE_PARCELAS + " parcelas.");
        }
        LocalDate novaData = exigirDataAteHoje(data, hoje);
        String novaDescricao = normalizarDescricao(descricao);
        UUID novaCategoriaId = validarCategoria(categoria, categoriaId);
        YearMonth novaFatura = exigirFatura(primeiraFatura);
        this.valor = novoValor;
        this.parcelas = novasParcelas;
        this.data = novaData;
        this.descricao = novaDescricao;
        this.categoriaId = novaCategoriaId;
        this.primeiraFatura = novaFatura;
        this.faturaEscolhida = faturaEscolhida;
    }

    /** Vale mesmo com a fatura paga: a categoria não muda o total. Nula tira a categoria. */
    public void trocarCategoria(Categoria categoria) {
        this.categoriaId = validarCategoria(categoria, categoriaId);
    }

    /** Quando as datas do cartão mudam, e só se foi o app que escolheu a fatura. */
    public void recalcularFatura(YearMonth novaFatura) {
        if (faturaEscolhida) {
            throw new IllegalStateException("A pessoa escolheu a fatura desta compra.");
        }
        this.primeiraFatura = exigirFatura(novaFatura);
    }

    public YearMonth getUltimaFatura() {
        return primeiraFatura.plusMonths(parcelas - 1L);
    }

    public boolean temParcelaEm(YearMonth mes) {
        return !mes.isBefore(primeiraFatura) && !mes.isAfter(getUltimaFatura());
    }

    /** O número da parcela que cai na fatura do mês, a partir de 1, sem contar as anteriores. */
    public int parcelaEm(YearMonth mes) {
        if (!temParcelaEm(mes)) {
            throw new IllegalArgumentException("A compra não tem parcela na fatura de " + mes + ".");
        }
        return (int) ChronoUnit.MONTHS.between(primeiraFatura, mes) + 1;
    }

    /** Com o sinal da compra. Os centavos que sobram da divisão ficam na primeira, e a soma dá sempre o total. */
    public BigDecimal valorDaParcela(int numero) {
        if (numero < 1 || numero > parcelas) {
            throw new IllegalArgumentException("A compra não tem a parcela " + numero + ".");
        }
        long total = emCentavos(valor);
        long centavos = total / parcelas;
        if (numero == 1) {
            centavos += total % parcelas;
        }
        return BigDecimal.valueOf(centavos, 2);
    }

    /** Com sinal, como no lançamento (ADR 0022): a compra é negativa, o estorno é positivo. */
    static BigDecimal validarValor(TipoCompra tipo, BigDecimal valor) {
        BigDecimal validado = Dinheiro.validar(valor);
        boolean sinalCerto = tipo == TipoCompra.COMPRA ? validado.signum() < 0 : validado.signum() > 0;
        if (!sinalCerto) {
            throw new RegraDeNegocioException(
                    "Valor inválido: compra é negativa, estorno é positivo e nenhum dos dois é zero.");
        }
        return validado;
    }

    private static int validarParcelas(TipoCompra tipo, int parcelas, BigDecimal valor) {
        if (parcelas < 1 || parcelas > MAXIMO_DE_PARCELAS) {
            throw new RegraDeNegocioException("O número de parcelas deve ser de 1 a " + MAXIMO_DE_PARCELAS + ".");
        }
        if (tipo == TipoCompra.ESTORNO && parcelas != 1) {
            throw new RegraDeNegocioException("O estorno não pode ser parcelado.");
        }
        exigirUmCentavoPorParcela(valor, parcelas);
        return parcelas;
    }

    static void exigirUmCentavoPorParcela(BigDecimal valor, int parcelas) {
        if (Math.abs(emCentavos(valor)) < parcelas) {
            throw new RegraDeNegocioException("Cada parcela deve ter pelo menos R$ 0,01.");
        }
    }

    /** A compra já aconteceu: o que ainda vai cair no cartão é previsto, e fica com as recorrências. */
    public static LocalDate exigirDataAteHoje(LocalDate data, LocalDate hoje) {
        if (data == null) {
            throw new RegraDeNegocioException("Informe a data da compra.");
        }
        if (data.isAfter(hoje)) {
            throw new RegraDeNegocioException("A data não pode ser depois de hoje.");
        }
        return data;
    }

    private static YearMonth exigirFatura(YearMonth fatura) {
        if (fatura == null) {
            throw new RegraDeNegocioException("Informe a fatura da compra.");
        }
        return fatura;
    }

    private static String normalizarDescricao(String descricao) {
        if (descricao == null || descricao.isBlank()) {
            return null;
        }
        String normalizada = descricao.trim();
        if (normalizada.length() > TAMANHO_MAXIMO_DESCRICAO) {
            throw new RegraDeNegocioException(
                    "A descrição pode ter no máximo " + TAMANHO_MAXIMO_DESCRICAO + " caracteres.");
        }
        return normalizada;
    }

    /** De despesa também no estorno: ele diminui o gasto da categoria, e não é uma receita. */
    private static UUID validarCategoria(Categoria categoria, UUID categoriaAtual) {
        if (categoria == null) {
            return null;
        }
        if (categoria.getTipo() != TipoCategoria.DESPESA) {
            throw new RegraDeNegocioException(
                    "A categoria " + categoria.getNome() + " é de receita, e no cartão só entram as de despesa.");
        }
        if (categoria.isArquivada() && !categoria.getId().equals(categoriaAtual)) {
            throw new RegraDeNegocioException(
                    "A categoria " + categoria.getNome() + " está arquivada. Desarquive-a para usar de novo.");
        }
        return categoria.getId();
    }

    static long emCentavos(BigDecimal valor) {
        return valor.movePointRight(2).longValueExact();
    }

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getCartaoId() {
        return cartaoId;
    }

    public TipoCompra getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    /** Só as que estão no app, como o {@link #getValor}. */
    public int getParcelas() {
        return parcelas;
    }

    /** As da compra original que vieram antes da primeira do app. Só para mostrar: nenhum cálculo de fatura as usa. */
    public int getParcelasAnteriores() {
        return parcelasAnteriores;
    }

    /** Contando as anteriores: a última de "3 de 3" também é de uma compra parcelada. */
    public boolean isParcelada() {
        return parcelas + parcelasAnteriores > 1;
    }

    /**
     * Se é o valor que a fatura já tinha no cadastro do cartão: gastos de semanas, com a data de um dia só. Não há um
     * campo para isso, então reconhece pela descrição, e deixa de reconhecer se a pessoa a mudar.
     */
    public boolean isValorInicialDaFatura() {
        return faturaEscolhida && DESCRICAO_DO_VALOR_INICIAL.equals(descricao);
    }

    public LocalDate getData() {
        return data;
    }

    /** Opcional. */
    public String getDescricao() {
        return descricao;
    }

    /** Nulo é "Sem categoria". */
    public UUID getCategoriaId() {
        return categoriaId;
    }

    public YearMonth getPrimeiraFatura() {
        return primeiraFatura;
    }

    public boolean isFaturaEscolhida() {
        return faturaEscolhida;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
