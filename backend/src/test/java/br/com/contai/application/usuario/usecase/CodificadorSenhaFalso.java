package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.port.CodificadorSenha;

/** "hash:<senha>": rápido e previsível, ao contrário do BCrypt. */
class CodificadorSenhaFalso implements CodificadorSenha {

    private int conferencias = 0;

    @Override
    public String codificar(String senhaPura) {
        return "hash:" + senhaPura;
    }

    @Override
    public boolean confere(String senhaPura, String hash) {
        conferencias++;
        return hash.equals(codificar(senhaPura));
    }

    /** Quantas vezes confere foi chamado: o login com e-mail inexistente também precisa conferir. */
    int conferencias() {
        return conferencias;
    }
}
