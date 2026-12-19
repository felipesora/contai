package br.com.contai.domain.recorrencia.model;

import br.com.contai.domain.categoria.model.Categoria;
import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import br.com.contai.domain.shared.model.Dinheiro;
import br.com.contai.domain.shared.model.RegraDeData;
import br.com.contai.domain.shared.model.TipoMovimento;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Locale;
import java.util.UUID;

/**
 * Receita ou despesa que se repete (ADR 0026). O previsto de cada mês é calculado a partir daqui, e não gravado:
 * mudar valor, conta, categoria ou regra vale para todos os previstos ainda não confirmados.
 */
public class Recorrencia {

    private static final int TAMANHO_MAXIMO_NOME = 100;

    private UUID id;
    private UUID userId;
    private UUID contaId;
    private UUID categoriaId;
    private String nome;
    private TipoMovimento tipo;
    private BigDecimal valor;
    private Frequencia frequencia;
    private Integer mesDoAno;
    private RegraDeData regra;
    private YearMonth inicio;
    private YearMonth fim;
    private Instant criadoEm;

    private Recorrencia() {}

    /**
     * {@code mesAtual} vem de quem chama, e não do {@code clock}, porque o relógio da aplicação é UTC. Quem chama
     * já conferiu que a conta e a categoria são do usuário. Tipo, frequência, mês do ano e início não mudam depois.
     */
    public static Recorrencia criar(
            UUID userId,
            String nome,
            TipoMovimento tipo,
            BigDecimal valor,
            Conta conta,
            Categoria categoria,
            Frequencia frequencia,
            Integer mesDoAno,
            RegraDeData regra,
            YearMonth inicio,
            YearMonth fim,
            YearMonth mesAtual,
            Clock clock) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe se a recorrência é receita ou despesa.");
        }
        Recorrencia r = new Recorrencia();
        r.id = UUID.randomUUID();
        r.userId = userId;
        r.tipo = tipo;
        r.nome = normalizarNome(nome);
        r.valor = validarValor(tipo, valor);
        r.contaId = validarConta(conta, null);
        r.categoriaId = validarCategoria(categoria, tipo, null);
        r.frequencia = exigirFrequencia(frequencia);
        r.mesDoAno = validarMesDoAno(frequencia, mesDoAno);
        r.regra = exigirRegra(regra);
        r.inicio = validarInicio(inicio, mesAtual);
        r.fim = validarFim(fim, inicio);
        r.criadoEm = Instant.now(clock);
        return r;
    }

    /**
     * A primeira ocorrência da recorrência que seria criada com estes dados, sem criar nada. Valida do mesmo jeito que
     * {@link #criar}: o que não passaria lá também não passa aqui. Na anual, o primeiro mês de referência é o próximo
     * {@code mesDoAno} a partir do início. Já passou é o mesmo critério do atrasado: data antes de hoje.
     *
     * @param mesAtual e {@code hoje} vêm de quem chama, no fuso do usuário
     */
    public static PrimeiraOcorrencia primeiraOcorrencia(
            TipoMovimento tipo,
            Frequencia frequencia,
            Integer mesDoAno,
            RegraDeData regra,
            YearMonth inicio,
            YearMonth mesAtual,
            LocalDate hoje) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe se a recorrência é receita ou despesa.");
        }
        exigirFrequencia(frequencia);
        Integer mes = validarMesDoAno(frequencia, mesDoAno);
        exigirRegra(regra);
        validarInicio(inicio, mesAtual);

        YearMonth referencia = inicio;
        if (frequencia == Frequencia.ANUAL) {
            referencia = inicio.withMonth(mes);
            if (referencia.isBefore(inicio)) {
                referencia = referencia.plusYears(1);
            }
        }
        LocalDate data = regra.dataEm(referencia, tipo);
        return new PrimeiraOcorrencia(referencia, data, data.isBefore(hoje));
    }

    public static Recorrencia reconstituir(
            UUID id,
            UUID userId,
            UUID contaId,
            UUID categoriaId,
            String nome,
            TipoMovimento tipo,
            BigDecimal valor,
            Frequencia frequencia,
            Integer mesDoAno,
            RegraDeData regra,
            YearMonth inicio,
            YearMonth fim,
            Instant criadoEm) {
        Recorrencia r = new Recorrencia();
        r.id = id;
        r.userId = userId;
        r.contaId = contaId;
        r.categoriaId = categoriaId;
        r.nome = nome;
        r.tipo = tipo;
        r.valor = valor;
        r.frequencia = frequencia;
        r.mesDoAno = mesDoAno;
        r.regra = regra;
        r.inicio = inicio;
        r.fim = fim;
        r.criadoEm = criadoEm;
        return r;
    }

    /**
     * Só os campos que podem mudar. A conta e a categoria atuais são aceitas mesmo arquivadas; uma nova precisa
     * estar ativa. {@code categoria} nula tira a categoria.
     */
    public void editar(
            String nome, BigDecimal valor, Conta conta, Categoria categoria, RegraDeData regra, YearMonth mesAtual) {
        if (isEncerrada(mesAtual)) {
            throw new RegraDeNegocioException("A recorrência está encerrada e não pode ser editada.");
        }
        String novoNome = normalizarNome(nome);
        BigDecimal novoValor = validarValor(tipo, valor);
        UUID novaContaId = validarConta(conta, contaId);
        UUID novaCategoriaId = validarCategoria(categoria, tipo, categoriaId);
        RegraDeData novaRegra = exigirRegra(regra);
        this.nome = novoNome;
        this.valor = novoValor;
        this.contaId = novaContaId;
        this.categoriaId = novaCategoriaId;
        this.regra = novaRegra;
    }

    /**
     * A pessoa escolhe o último mês de referência. Pode ser um mês passado: os atrasados depois dele somem, e é
     * assim que se descarta uma recorrência esquecida. Os confirmados ficam, por isso o último mês não pode ser
     * anterior a eles.
     *
     * @param ultimoConfirmado o mês de referência mais recente já confirmado, ou nulo
     */
    public void encerrar(YearMonth ultimoMes, YearMonth ultimoConfirmado, YearMonth mesAtual) {
        if (isEncerrada(mesAtual)) {
            throw new RegraDeNegocioException("A recorrência já está encerrada.");
        }
        if (ultimoMes == null) {
            throw new RegraDeNegocioException("Informe o último mês da recorrência.");
        }
        if (ultimoMes.isBefore(inicio)) {
            throw new RegraDeNegocioException("O último mês não pode ser antes do início, " + formatar(inicio) + ".");
        }
        if (ultimoConfirmado != null && ultimoMes.isBefore(ultimoConfirmado)) {
            throw new RegraDeNegocioException(
                    "O último mês não pode ser antes de " + formatar(ultimoConfirmado) + ", que já foi confirmado.");
        }
        this.fim = ultimoMes;
    }

    private static String formatar(YearMonth mes) {
        return "%02d/%d".formatted(mes.getMonthValue(), mes.getYear());
    }

    /** O fim é o último mês de referência, inclusive: no próprio mês do fim ela ainda não está encerrada. */
    public boolean isEncerrada(YearMonth mesAtual) {
        return fim != null && fim.isBefore(mesAtual);
    }

    /** Se existe uma ocorrência com esse mês de referência: entre o início e o fim e, na anual, só o mês dela. */
    public boolean temMesDeReferencia(YearMonth mesReferencia) {
        if (mesReferencia.isBefore(inicio) || (fim != null && mesReferencia.isAfter(fim))) {
            return false;
        }
        return frequencia == Frequencia.MENSAL || mesReferencia.getMonthValue() == mesDoAno;
    }

    /**
     * O dia pela regra, já ajustado para dia de banco (ADR 0025). Pode cair fora do mês de referência: o aluguel do
     * dia 31 de janeiro de 2027, que é domingo, cai em 01/02 e continua sendo a ocorrência de janeiro.
     */
    public LocalDate dataPelaRegra(YearMonth mesReferencia) {
        return regra.dataEm(mesReferencia, tipo);
    }

    private static String normalizarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("Informe o nome da recorrência.");
        }
        String normalizado = nome.trim();
        if (normalizado.length() > TAMANHO_MAXIMO_NOME) {
            throw new RegraDeNegocioException("Use no máximo " + TAMANHO_MAXIMO_NOME + " caracteres.");
        }
        return normalizado;
    }

    /** Com sinal, como no lançamento (ADR 0022): receita positiva, despesa negativa. */
    private static BigDecimal validarValor(TipoMovimento tipo, BigDecimal valor) {
        BigDecimal emCentavos = Dinheiro.validar(valor);
        boolean sinalCerto = tipo == TipoMovimento.RECEITA ? emCentavos.signum() > 0 : emCentavos.signum() < 0;
        if (!sinalCerto) {
            throw new RegraDeNegocioException(
                    "Valor inválido: receita é positiva, despesa é negativa e nenhuma recorrência tem valor zero.");
        }
        return emCentavos;
    }

    private static UUID validarConta(Conta conta, UUID contaAtual) {
        if (conta == null) {
            throw new RegraDeNegocioException("Informe a conta da recorrência.");
        }
        // Arquivar a conta não apaga a recorrência que já a usa; só impede escolhê-la de novo
        if (conta.isArquivada() && !conta.getId().equals(contaAtual)) {
            throw new RegraDeNegocioException(
                    "A conta " + conta.getNome() + " está arquivada. Desarquive-a para usar de novo.");
        }
        return conta.getId();
    }

    private static UUID validarCategoria(Categoria categoria, TipoMovimento tipo, UUID categoriaAtual) {
        if (categoria == null) {
            return null;
        }
        if (!categoria.getTipo().name().equals(tipo.name())) {
            throw new RegraDeNegocioException("A categoria " + categoria.getNome() + " é de "
                    + nomeDoTipo(categoria.getTipo().name()) + ", e esta recorrência é uma "
                    + nomeDoTipo(tipo.name()) + ".");
        }
        if (categoria.isArquivada() && !categoria.getId().equals(categoriaAtual)) {
            throw new RegraDeNegocioException(
                    "A categoria " + categoria.getNome() + " está arquivada. Desarquive-a para usar de novo.");
        }
        return categoria.getId();
    }

    private static Frequencia exigirFrequencia(Frequencia frequencia) {
        if (frequencia == null) {
            throw new RegraDeNegocioException("Informe a frequência: mensal ou anual.");
        }
        return frequencia;
    }

    private static Integer validarMesDoAno(Frequencia frequencia, Integer mesDoAno) {
        if (frequencia == Frequencia.MENSAL) {
            if (mesDoAno != null) {
                throw new RegraDeNegocioException("A recorrência mensal não tem mês do ano.");
            }
            return null;
        }
        if (mesDoAno == null || mesDoAno < 1 || mesDoAno > 12) {
            throw new RegraDeNegocioException("Informe o mês do ano da recorrência anual, de 1 a 12.");
        }
        return mesDoAno;
    }

    private static RegraDeData exigirRegra(RegraDeData regra) {
        if (regra == null) {
            throw new RegraDeNegocioException("Informe em que dia a recorrência cai.");
        }
        return regra;
    }

    private static YearMonth validarInicio(YearMonth inicio, YearMonth mesAtual) {
        if (inicio == null) {
            throw new RegraDeNegocioException("Informe o mês de início.");
        }
        if (inicio.isBefore(mesAtual)) {
            throw new RegraDeNegocioException("O início deve ser o mês atual ou um mês futuro.");
        }
        return inicio;
    }

    private static YearMonth validarFim(YearMonth fim, YearMonth inicio) {
        if (fim != null && fim.isBefore(inicio)) {
            throw new RegraDeNegocioException("O fim não pode ser antes do início.");
        }
        return fim;
    }

    private static String nomeDoTipo(String tipo) {
        return tipo.toLowerCase(Locale.ROOT);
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

    public UUID getCategoriaId() {
        return categoriaId;
    }

    public String getNome() {
        return nome;
    }

    public TipoMovimento getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public Frequencia getFrequencia() {
        return frequencia;
    }

    public Integer getMesDoAno() {
        return mesDoAno;
    }

    public RegraDeData getRegra() {
        return regra;
    }

    public YearMonth getInicio() {
        return inicio;
    }

    public YearMonth getFim() {
        return fim;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
