package br.com.contai.application.usuario.exception;

/**
 * Usuário BLOQUEADO pelo ADMIN (403). Só é lançada depois de a senha conferir: antes disso, quem
 * não sabe a senha não pode descobrir a situação da conta.
 */
public class AcessoBloqueadoException extends RuntimeException {

    public AcessoBloqueadoException() {
        super("Acesso bloqueado.");
    }
}
