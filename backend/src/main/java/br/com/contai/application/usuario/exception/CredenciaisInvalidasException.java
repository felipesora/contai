package br.com.contai.application.usuario.exception;

/**
 * Login recusado (401). A mensagem é sempre a mesma, exista ou não o e-mail, para a resposta não
 * revelar quais contas existem (ADR 0018).
 */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos.");
    }
}
