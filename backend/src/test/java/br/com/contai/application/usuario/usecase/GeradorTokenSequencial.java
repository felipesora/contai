package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.port.GeradorTokenAleatorio;

/** Gera token-1, token-2, ...: previsível nos testes, ao contrário do gerador real. */
class GeradorTokenSequencial implements GeradorTokenAleatorio {

    private int contador = 0;

    @Override
    public String gerar() {
        contador++;
        return "token-" + contador;
    }
}
