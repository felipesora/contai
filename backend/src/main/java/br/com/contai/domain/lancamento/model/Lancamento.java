package br.com.contai.domain.lancamento.model;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

public class Lancamento {

    private static final int TAMANHO_MAXIMO_DESCRICAO = 255;

    private UUID id;
    private UUID userId;
    private UUID contaId;
    private TipoLancamento tipo;
    private BigDecimal valor;
    private LocalDate data;
    private String descricao;
    private UUID transferenciaId;
    /** Só em receita e despesa, e opcional: nulo é "Sem categoria" (ADR 0024). */
    private UUID categoriaId;

    private boolean incluidoNoSaldoInicial;
    private Instant criadoEm;

    private Lancamento() {}

    /**
     * Receita ou despesa. Transferência e saldo inicial têm fábricas próprias. {@code hoje} vem de quem chama,
     * como em {@code Conta.criar}, porque o relógio da aplicação é UTC. {@code categoria} é opcional; quem chama
     * já conferiu que ela é do usuário.
     */
    public static Lancamento criar(
            UUID userId,
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Categoria categoria,
            boolean incluidoNoSaldoInicial,
            LocalDate hoje,
            Clock clock) {
        return receitaOuDespesa(
                userId, contaId, tipo, valor, data, descricao, categoria, null, incluidoNoSaldoInicial, hoje, clock);
    }

    /**
     * Confirmação de um previsto: as mesmas regras do {@link #criar}, mas a categoria é a da recorrência, e por
     * isso vale mesmo arquivada depois do cadastro, como a categoria atual no {@link #editar}.
     */
    public static Lancamento criarPelaRecorrencia(
            UUID userId,
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Categoria categoriaDaRecorrencia,
            boolean incluidoNoSaldoInicial,
            LocalDate hoje,
            Clock clock) {
        UUID categoriaEmUso = categoriaDaRecorrencia == null ? null : categoriaDaRecorrencia.getId();
        return receitaOuDespesa(
                userId,
                contaId,
                tipo,
                valor,
                data,
                descricao,
                categoriaDaRecorrencia,
                categoriaEmUso,
                incluidoNoSaldoInicial,
                hoje,
                clock);
    }

    private static Lancamento receitaOuDespesa(
            UUID userId,
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Categoria categoria,
            UUID categoriaEmUso,
            boolean incluidoNoSaldoInicial,
            LocalDate hoje,
            Clock clock) {
        if (tipo != TipoLancamento.RECEITA && tipo != TipoLancamento.DESPESA) {
            throw new RegraDeNegocioException("Só receita ou despesa são lançadas direto.");
        }
        exigirDataAteHoje(data, hoje);
        Lancamento l = novo(userId, contaId, tipo, valor, data, descricao, null, incluidoNoSaldoInicial, clock);
        l.categoriaId = validarCategoria(categoria, tipo, categoriaEmUso);
        return l;
    }

    /** Criado pelo sistema, nunca pelo usuário; o valor vem de Conta.calcularSaldoInicial. */
    public static Lancamento criarSaldoInicial(
            UUID userId, UUID contaId, BigDecimal valor, LocalDate data, Clock clock) {
        return novo(userId, contaId, TipoLancamento.SALDO_INICIAL, valor, data, "Saldo inicial", null, false, clock);
    }

    /**
     * Criado só pelo pagamento da fatura (ADR 0027), sempre pelo total dela. Não é editado: para corrigir, a pessoa
     * exclui o pagamento e paga de novo.
     */
    public static Lancamento criarPagamentoDeFatura(
            UUID userId,
            UUID contaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoInicial,
            LocalDate hoje,
            Clock clock) {
        exigirDataAteHoje(data, hoje);
        TipoLancamento tipo = TipoLancamento.PAGAMENTO_FATURA;
        return novo(userId, contaId, tipo, valor, data, descricao, null, incluidoNoSaldoInicial, clock);
    }

    static Lancamento criarLinhaDeTransferencia(
            UUID userId,
            UUID contaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            UUID transferenciaId,
            boolean incluidoNoSaldoInicial,
            Clock clock) {
        return novo(
                userId,
                contaId,
                TipoLancamento.TRANSFERENCIA,
                valor,
                data,
                descricao,
                transferenciaId,
                incluidoNoSaldoInicial,
                clock);
    }

    public static Lancamento reconstituir(
            UUID id,
            UUID userId,
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            UUID transferenciaId,
            UUID categoriaId,
            boolean incluidoNoSaldoInicial,
            Instant criadoEm) {
        Lancamento l = new Lancamento();
        l.id = id;
        l.userId = userId;
        l.contaId = contaId;
        l.tipo = tipo;
        l.valor = valor;
        l.data = data;
        l.descricao = descricao;
        l.transferenciaId = transferenciaId;
        l.categoriaId = categoriaId;
        l.incluidoNoSaldoInicial = incluidoNoSaldoInicial;
        l.criadoEm = criadoEm;
        return l;
    }

    private static Lancamento novo(
            UUID userId,
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            UUID transferenciaId,
            boolean incluidoNoSaldoInicial,
            Clock clock) {
        Lancamento l = new Lancamento();
        l.id = UUID.randomUUID();
        l.userId = userId;
        l.contaId = contaId;
        l.tipo = tipo;
        l.valor = validarValor(tipo, valor);
        l.data = exigirData(data);
        l.descricao = normalizarDescricao(descricao);
        l.transferenciaId = transferenciaId;
        l.incluidoNoSaldoInicial = incluidoNoSaldoInicial;
        l.criadoEm = Instant.now(clock);
        return l;
    }

    /** {@code categoria} nula tira a categoria; a mesma que já está no lançamento é mantida mesmo arquivada. */
    public void editar(
            BigDecimal valor,
            LocalDate data,
            String descricao,
            Categoria categoria,
            boolean incluidoNoSaldoInicial,
            LocalDate hoje) {
        if (tipo == TipoLancamento.SALDO_INICIAL) {
            throw new RegraDeNegocioException(
                    "O saldo inicial não é editado direto: corrija o saldo de hoje da conta.");
        }
        if (tipo == TipoLancamento.TRANSFERENCIA) {
            throw new RegraDeNegocioException("As duas linhas de uma transferência são editadas juntas.");
        }
        if (tipo == TipoLancamento.PAGAMENTO_FATURA) {
            throw new RegraDeNegocioException(
                    "O pagamento da fatura não é editado: exclua o pagamento e pague de novo.");
        }
        BigDecimal novoValor = validarValor(tipo, valor);
        LocalDate novaData = exigirDataAteHoje(data, hoje);
        String novaDescricao = normalizarDescricao(descricao);
        UUID novaCategoriaId = validarCategoria(categoria, tipo, categoriaId);
        this.valor = novoValor;
        this.data = novaData;
        this.descricao = novaDescricao;
        this.categoriaId = novaCategoriaId;
        this.incluidoNoSaldoInicial = incluidoNoSaldoInicial;
    }

    /**
     * Troca só a categoria, sem mexer em valor, data, descrição nem na inclusão no saldo informado: a tela troca a
     * categoria na lista sem reenviar o resto. {@code categoria} nula tira a categoria; a mesma que já está no
     * lançamento é mantida mesmo arquivada.
     */
    public void trocarCategoria(Categoria categoria) {
        // Antes do validarCategoria, que aceitaria nulo sem reclamar
        if (tipo == TipoLancamento.PAGAMENTO_FATURA) {
            throw new RegraDeNegocioException("O pagamento da fatura não tem categoria: ela fica nas compras.");
        }
        if (tipo != TipoLancamento.RECEITA && tipo != TipoLancamento.DESPESA) {
            throw new RegraDeNegocioException("Transferência e saldo inicial não têm categoria.");
        }
        this.categoriaId = validarCategoria(categoria, tipo, categoriaId);
    }

    /** Usado só pela Transferencia, que edita as duas linhas juntas. {@code novaInclusao} nula mantém a gravada. */
    void editarLinhaDeTransferencia(BigDecimal valor, LocalDate data, String descricao, Boolean novaInclusao) {
        if (tipo != TipoLancamento.TRANSFERENCIA) {
            throw new IllegalStateException("Só uma linha de transferência é editada por aqui.");
        }
        BigDecimal novoValor = validarValor(tipo, valor);
        LocalDate novaData = exigirData(data);
        String novaDescricao = normalizarDescricao(descricao);
        this.valor = novoValor;
        this.data = novaData;
        this.descricao = novaDescricao;
        if (novaInclusao != null) {
            this.incluidoNoSaldoInicial = novaInclusao;
        }
    }

    /**
     * Se a correção do saldo de hoje vai tratar este lançamento como já incluído no valor informado (ADR 0022): é de
     * hoje, não é o SALDO_INICIAL e ainda não foi incluído numa correção anterior.
     */
    public boolean entraNaCorrecaoDeHoje(LocalDate hoje) {
        return tipo != TipoLancamento.SALDO_INICIAL && data.isEqual(hoje) && !incluidoNoSaldoInicial;
    }

    /**
     * Ao corrigir o saldo de hoje, o lançamento de hoje que já existe está no valor que a pessoa informou
     * (ADR 0022). Serve também para linha de transferência, que o {@link #editar} recusa: só a linha da conta
     * corrigida muda.
     */
    public void marcarComoIncluidoNoSaldoInicial() {
        if (tipo == TipoLancamento.SALDO_INICIAL) {
            throw new IllegalStateException("O SALDO_INICIAL não entra no saldo informado.");
        }
        this.incluidoNoSaldoInicial = true;
    }

    public void recalcularSaldoInicial(BigDecimal novoValor, LocalDate novaData) {
        if (tipo != TipoLancamento.SALDO_INICIAL) {
            throw new IllegalStateException("Só o lançamento SALDO_INICIAL é recalculado.");
        }
        BigDecimal valorValidado = Dinheiro.validar(novoValor);
        this.data = exigirData(novaData);
        this.valor = valorValidado;
    }

    /**
     * Regras da categoria do lançamento (ADR 0024), as mesmas ao criar e ao editar. O banco também recusa
     * categoria de outro usuário ou de outro tipo, pela chave estrangeira de três colunas; aqui a recusa vira 422.
     */
    private static UUID validarCategoria(Categoria categoria, TipoLancamento tipo, UUID categoriaAtual) {
        if (categoria == null) {
            return null;
        }
        if (!categoria.getTipo().name().equals(tipo.name())) {
            throw new RegraDeNegocioException("A categoria " + categoria.getNome() + " é de "
                    + nomeDoTipo(categoria.getTipo().name()) + ", e este lançamento é uma "
                    + nomeDoTipo(tipo.name()) + ".");
        }
        // Arquivar tira a categoria das opções, mas não dos lançamentos que já a usam
        if (categoria.isArquivada() && !categoria.getId().equals(categoriaAtual)) {
            throw new RegraDeNegocioException(
                    "A categoria " + categoria.getNome() + " está arquivada. Desarquive-a para usar de novo.");
        }
        return categoria.getId();
    }

    private static String nomeDoTipo(String tipo) {
        return tipo.toLowerCase(Locale.ROOT);
    }

    private static BigDecimal validarValor(TipoLancamento tipo, BigDecimal valor) {
        BigDecimal emCentavos = Dinheiro.validar(valor);
        boolean sinalCerto = switch (tipo) {
            case RECEITA -> emCentavos.signum() > 0;
            case DESPESA, PAGAMENTO_FATURA -> emCentavos.signum() < 0;
            case TRANSFERENCIA -> emCentavos.signum() != 0;
            case SALDO_INICIAL -> true;
        };
        if (!sinalCerto) {
            throw new RegraDeNegocioException(
                    "Valor inválido: receita é positiva, despesa é negativa e nenhum lançamento tem valor zero.");
        }
        return emCentavos;
    }

    private static LocalDate exigirData(LocalDate data) {
        if (data == null) {
            throw new RegraDeNegocioException("Informe a data do lançamento.");
        }
        return data;
    }

    /** Todo lançamento já aconteceu (ADR 0022): o previsto fica com recorrências e faturas. */
    static LocalDate exigirDataAteHoje(LocalDate data, LocalDate hoje) {
        exigirData(data);
        if (data.isAfter(hoje)) {
            throw new RegraDeNegocioException("A data não pode ser depois de hoje.");
        }
        return data;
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

    public UUID getId() {
        return id;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getContaId() {
        return contaId;
    }

    public TipoLancamento getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public LocalDate getData() {
        return data;
    }

    public String getDescricao() {
        return descricao;
    }

    public UUID getTransferenciaId() {
        return transferenciaId;
    }

    public UUID getCategoriaId() {
        return categoriaId;
    }

    public boolean isIncluidoNoSaldoInicial() {
        return incluidoNoSaldoInicial;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
