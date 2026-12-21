package br.com.contai.domain.cartao.model;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.model.TipoConta;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/** Cartão de crédito (ADR 0027). As faturas são calculadas a partir das regras de data, e não gravadas. */
public class Cartao {

    private static final int TAMANHO_MAXIMO_NOME = 100;

    private UUID id;
    private UUID userId;
    private String nome;
    private UUID contaId;
    private BigDecimal limite;
    private RegrasDoCartao regras;
    private YearMonth primeiraFatura;
    private boolean arquivado;
    private Instant criadoEm;

    private Cartao() {}

    /**
     * A primeira fatura é a que já fechou e ainda não venceu, porque a pessoa ainda vai pagá-la; se não houver, é a
     * aberta. {@code hoje} vem de quem chama, e não do {@code clock}, porque o relógio da aplicação é UTC. Quem chama
     * já conferiu que a conta é do usuário.
     */
    public static Cartao criar(
            UUID userId,
            String nome,
            RegrasDoCartao regras,
            Conta conta,
            BigDecimal limite,
            LocalDate hoje,
            Clock clock) {
        Cartao c = new Cartao();
        c.id = UUID.randomUUID();
        c.userId = userId;
        c.nome = normalizarNome(nome);
        c.regras = exigirRegras(regras);
        c.contaId = validarConta(conta, null);
        c.limite = validarLimite(limite);
        CicloDoCartao ciclo = CicloDoCartao.semAjustes(regras);
        c.primeiraFatura = ciclo.faturasAVencer(hoje).getFirst();
        c.criadoEm = Instant.now(clock);
        return c;
    }

    public static Cartao reconstituir(
            UUID id,
            UUID userId,
            String nome,
            UUID contaId,
            BigDecimal limite,
            RegrasDoCartao regras,
            YearMonth primeiraFatura,
            boolean arquivado,
            Instant criadoEm) {
        Cartao c = new Cartao();
        c.id = id;
        c.userId = userId;
        c.nome = nome;
        c.contaId = contaId;
        c.limite = limite;
        c.regras = regras;
        c.primeiraFatura = primeiraFatura;
        c.arquivado = arquivado;
        c.criadoEm = criadoEm;
        return c;
    }

    /**
     * A conta atual é aceita mesmo arquivada; uma nova precisa estar ativa. {@code limite} nulo tira o limite. A
     * primeira fatura não muda, nem quando as datas mudam.
     */
    public void editar(String nome, RegrasDoCartao regras, Conta conta, BigDecimal limite) {
        exigirAtivo();
        String novoNome = normalizarNome(nome);
        RegrasDoCartao novasRegras = exigirRegras(regras);
        UUID novaContaId = validarConta(conta, contaId);
        BigDecimal novoLimite = validarLimite(limite);
        this.nome = novoNome;
        this.regras = novasRegras;
        this.contaId = novaContaId;
        this.limite = novoLimite;
    }

    public void arquivar() {
        exigirAtivo();
        this.arquivado = true;
    }

    public void desarquivar() {
        if (!arquivado) {
            throw new RegraDeNegocioException("O cartão já está ativo.");
        }
        this.arquivado = false;
    }

    private void exigirAtivo() {
        if (arquivado) {
            throw new RegraDeNegocioException("O cartão está arquivado.");
        }
    }

    private static String normalizarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("Informe o nome do cartão.");
        }
        String normalizado = nome.trim();
        if (normalizado.length() > TAMANHO_MAXIMO_NOME) {
            throw new RegraDeNegocioException("Use no máximo " + TAMANHO_MAXIMO_NOME + " caracteres.");
        }
        return normalizado;
    }

    private static RegrasDoCartao exigirRegras(RegrasDoCartao regras) {
        if (regras == null) {
            throw new RegraDeNegocioException("Informe os dias em que o cartão fecha e vence.");
        }
        return regras;
    }

    private static UUID validarConta(Conta conta, UUID contaAtual) {
        if (conta == null) {
            throw new RegraDeNegocioException("Informe a conta que paga a fatura.");
        }
        if (conta.getTipo() == TipoConta.INVESTIMENTO) {
            throw new RegraDeNegocioException("Uma conta de investimento não pode pagar a fatura.");
        }
        // Arquivar a conta não muda o cartão que já a usa; só impede escolhê-la de novo
        if (conta.isArquivada() && !conta.getId().equals(contaAtual)) {
            throw new RegraDeNegocioException(
                    "A conta " + conta.getNome() + " está arquivada. Desarquive-a para usar de novo.");
        }
        return conta.getId();
    }

    private static BigDecimal validarLimite(BigDecimal limite) {
        if (limite == null) {
            return null;
        }
        BigDecimal validado = Dinheiro.validar(limite);
        if (validado.signum() <= 0) {
            throw new RegraDeNegocioException("O limite deve ser maior que zero.");
        }
        return validado;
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

    public UUID getContaId() {
        return contaId;
    }

    public BigDecimal getLimite() {
        return limite;
    }

    public RegrasDoCartao getRegras() {
        return regras;
    }

    public YearMonth getPrimeiraFatura() {
        return primeiraFatura;
    }

    public boolean isArquivado() {
        return arquivado;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
