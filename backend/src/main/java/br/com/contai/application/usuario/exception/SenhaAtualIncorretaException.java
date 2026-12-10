package br.com.contai.application.usuario.exception;

import br.com.contai.domain.shared.exception.RegraDeNegocioException;

/**
 * Senha atual errada na troca de senha (422, não 401: a sessão é válida). Tem classe própria para o
 * @Transactional poder usar noRollbackFor só nela: a tentativa falha é salva antes da exceção.
 */
public class SenhaAtualIncorretaException extends RegraDeNegocioException {

    public SenhaAtualIncorretaException() {
        super("A senha atual está incorreta.");
    }
}
