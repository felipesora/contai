package br.com.contai.domain.cartao.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * Compra ou estorno no cartão (ADR 0027). Não mexe no saldo. A parcelada é uma compra só: guarda o valor total, e cada
 * parcela é calculada.
 */
public class Compra {

    private static final int MAXIMO_DE_PARCELAS = 48;

    private UUID id;
    private UUID userId;
    private UUID cartaoId;
    private TipoCompra tipo;
    private BigDecimal valor;
    private int parcelas;
    private LocalDate data;
    private YearMonth primeiraFatura;

    private Compra() {}

    /** {@code primeiraFatura} vem de {@link CicloDoCartao#faturaDe} ou da escolha da pessoa. */
    public static Compra criar(
            Cartao cartao, TipoCompra tipo, BigDecimal valor, int parcelas, LocalDate data, YearMonth primeiraFatura) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe se é compra ou estorno.");
        }
        if (data == null) {
            throw new RegraDeNegocioException("Informe a data.");
        }
        if (primeiraFatura == null) {
            throw new RegraDeNegocioException("Informe a fatura da compra.");
        }
        Compra c = new Compra();
        c.id = UUID.randomUUID();
        c.userId = cartao.getUserId();
        c.cartaoId = cartao.getId();
        c.tipo = tipo;
        c.valor = validarValor(tipo, valor);
        c.parcelas = validarParcelas(tipo, parcelas, c.valor);
        c.data = data;
        c.primeiraFatura = primeiraFatura;
        return c;
    }

    public YearMonth getUltimaFatura() {
        return primeiraFatura.plusMonths(parcelas - 1L);
    }

    public boolean temParcelaEm(YearMonth mes) {
        return !mes.isBefore(primeiraFatura) && !mes.isAfter(getUltimaFatura());
    }

    /** O número da parcela que cai na fatura do mês, a partir de 1. */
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
    private static BigDecimal validarValor(TipoCompra tipo, BigDecimal valor) {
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
        if (Math.abs(emCentavos(valor)) < parcelas) {
            throw new RegraDeNegocioException("Cada parcela deve ter pelo menos R$ 0,01.");
        }
        return parcelas;
    }

    private static long emCentavos(BigDecimal valor) {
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

    public int getParcelas() {
        return parcelas;
    }

    public LocalDate getData() {
        return data;
    }

    public YearMonth getPrimeiraFatura() {
        return primeiraFatura;
    }
}
