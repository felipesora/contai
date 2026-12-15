package br.com.contai.application.usuario.port;

/**
 * Gera e confere o hash de senhas; a implementação fica na infra (ADR 0018: BCrypt via
 * DelegatingPasswordEncoder). A senha deve passar por RegrasSenha.validar antes de ser codificada.
 */
public interface CodificadorSenha {

    String codificar(String senhaPura);

    /** O hash não pode ser recalculado e comparado: cada codificação usa um salt aleatório. */
    boolean confere(String senhaPura, String hash);
}
