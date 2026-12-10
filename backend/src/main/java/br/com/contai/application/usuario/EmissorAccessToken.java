package br.com.contai.application.usuario;

import br.com.contai.domain.usuario.Usuario;

/** Emite o access token; a implementação fica na infra. */
public interface EmissorAccessToken {

    /**
     * JWT de curta duração (15 minutos, ADR 0018) com o id do usuário (sub) e a versão do token (ver).
     * O papel não vai no token: o filtro lê do banco a cada requisição.
     */
    String emitir(Usuario usuario);
}
