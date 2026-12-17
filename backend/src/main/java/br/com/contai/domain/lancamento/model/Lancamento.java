package br.com.contai.domain.lancamento.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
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
    private boolean incluidoNoSaldoInicial;
    private Instant criadoEm;

    private Lancamento() {}

    /**
     * Receita ou despesa. Transferência e saldo inicial têm fábricas próprias. {@code hoje} vem de quem chama,
     * como em {@code Conta.criar}, porque o relógio da aplicação é UTC.
     */
    public static Lancamento criar(
            UUID userId,
            UUID contaId,
            TipoLancamento tipo,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            boolean incluidoNoSaldoInicial,
            LocalDate hoje,
            Clock clock) {
        if (tipo != TipoLancamento.RECEITA && tipo != TipoLancamento.DESPESA) {
            throw new RegraDeNegocioException("Só receita ou despesa são lançadas direto.");
        }
        exigirDataAteHoje(data, hoje);
        return novo(userId, contaId, tipo, valor, data, descricao, null, incluidoNoSaldoInicial, clock);
    }

    /** Criado pelo sistema, nunca pelo usuário; o valor vem de Conta.calcularSaldoInicial. */
    public static Lancamento criarSaldoInicial(
            UUID userId, UUID contaId, BigDecimal valor, LocalDate data, Clock clock) {
        return novo(userId, contaId, TipoLancamento.SALDO_INICIAL, valor, data, "Saldo inicial", null, false, clock);
    }

    static Lancamento criarLinhaDeTransferencia(
            UUID userId,
            UUID contaId,
            BigDecimal valor,
            LocalDate data,
            String descricao,
            UUID transferenciaId,
            Clock clock) {
        return novo(
                userId, contaId, TipoLancamento.TRANSFERENCIA, valor, data, descricao, transferenciaId, false, clock);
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

    public void editar(
            BigDecimal valor, LocalDate data, String descricao, boolean incluidoNoSaldoInicial, LocalDate hoje) {
        if (tipo == TipoLancamento.SALDO_INICIAL) {
            throw new RegraDeNegocioException(
                    "O saldo inicial não é editado direto: corrija o saldo de hoje da conta.");
        }
        if (tipo == TipoLancamento.TRANSFERENCIA) {
            throw new RegraDeNegocioException("As duas linhas de uma transferência são editadas juntas.");
        }
        BigDecimal novoValor = validarValor(tipo, valor);
        LocalDate novaData = exigirDataAteHoje(data, hoje);
        String novaDescricao = normalizarDescricao(descricao);
        this.valor = novoValor;
        this.data = novaData;
        this.descricao = novaDescricao;
        this.incluidoNoSaldoInicial = incluidoNoSaldoInicial;
    }

    /** Usado só pela Transferencia, que edita as duas linhas juntas. */
    void editarLinhaDeTransferencia(BigDecimal valor, LocalDate data, String descricao) {
        if (tipo != TipoLancamento.TRANSFERENCIA) {
            throw new IllegalStateException("Só uma linha de transferência é editada por aqui.");
        }
        BigDecimal novoValor = validarValor(tipo, valor);
        LocalDate novaData = exigirData(data);
        String novaDescricao = normalizarDescricao(descricao);
        this.valor = novoValor;
        this.data = novaData;
        this.descricao = novaDescricao;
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

    private static BigDecimal validarValor(TipoLancamento tipo, BigDecimal valor) {
        BigDecimal emCentavos = Dinheiro.validar(valor);
        boolean sinalCerto = switch (tipo) {
            case RECEITA -> emCentavos.signum() > 0;
            case DESPESA -> emCentavos.signum() < 0;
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

    public boolean isIncluidoNoSaldoInicial() {
        return incluidoNoSaldoInicial;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
