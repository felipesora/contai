package br.com.contai.application.usuario.port;

/** Gera valores aleatórios imprevisíveis; a implementação fica na infra. */
public interface GeradorTokenAleatorio {

    /**
     * Valor de 256 bits de fonte criptograficamente segura, em texto seguro para cookie. Serve para o
     * refresh token e para a senha temporária.
     */
    String gerar();
}
