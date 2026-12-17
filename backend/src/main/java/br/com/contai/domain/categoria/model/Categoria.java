package br.com.contai.domain.categoria.model;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** Categoria de receita ou de despesa de um usuário (ADR 0024). */
public class Categoria {

    private static final int TAMANHO_MAXIMO_NOME = 100;

    private UUID id;
    private UUID userId;
    private String nome;
    private TipoCategoria tipo;
    private boolean arquivada;
    private Instant criadoEm;

    private Categoria() {}

    public static Categoria criar(UUID userId, String nome, TipoCategoria tipo, Clock clock) {
        if (tipo == null) {
            throw new RegraDeNegocioException("Informe o tipo da categoria.");
        }
        Categoria c = new Categoria();
        c.id = UUID.randomUUID();
        c.userId = userId;
        c.nome = normalizarNome(nome);
        c.tipo = tipo;
        c.criadoEm = Instant.now(clock);
        return c;
    }

    public static Categoria reconstituir(
            UUID id, UUID userId, String nome, TipoCategoria tipo, boolean arquivada, Instant criadoEm) {
        Categoria c = new Categoria();
        c.id = id;
        c.userId = userId;
        c.nome = nome;
        c.tipo = tipo;
        c.arquivada = arquivada;
        c.criadoEm = criadoEm;
        return c;
    }

    /**
     * Os lançamentos guardam só o id, então o nome novo aparece também nos antigos. O tipo não muda: com
     * lançamentos, trocar despesa por receita mudaria os totais do passado.
     */
    public void renomear(String nome) {
        if (arquivada) {
            throw new RegraDeNegocioException("A categoria está arquivada. Desarquive para renomear.");
        }
        this.nome = normalizarNome(nome);
    }

    /** Some das opções, mas continua nos lançamentos que já a usam. */
    public void arquivar() {
        if (arquivada) {
            throw new RegraDeNegocioException("A categoria já está arquivada.");
        }
        this.arquivada = true;
    }

    public void desarquivar() {
        if (!arquivada) {
            throw new RegraDeNegocioException("A categoria já está ativa.");
        }
        this.arquivada = false;
    }

    /** Nome obrigatório, sem espaços nas pontas. */
    public static String normalizarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new RegraDeNegocioException("Informe o nome da categoria.");
        }
        String normalizado = nome.trim();
        if (normalizado.length() > TAMANHO_MAXIMO_NOME) {
            throw new RegraDeNegocioException("Use no máximo " + TAMANHO_MAXIMO_NOME + " caracteres.");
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

    public TipoCategoria getTipo() {
        return tipo;
    }

    public boolean isArquivada() {
        return arquivada;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
