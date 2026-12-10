package br.com.contai.application.usuario.exception;

/**
 * Refresh token ausente, expirado, revogado ou reusado (401). O motivo não vai na resposta: o
 * frontend só precisa saber que deve mandar a pessoa para o login.
 */
public class SessaoInvalidaException extends RuntimeException {

    public SessaoInvalidaException() {
        super("Sessão inválida ou expirada. Entre novamente.");
    }
}
