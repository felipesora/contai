package br.com.contai.application.usuario.usecase;

import br.com.contai.application.usuario.port.EmissorAccessToken;
import br.com.contai.domain.usuario.model.Usuario;

/** "access:<id>:v<versao>": deixa o teste conferir para quem e com qual versão o token saiu. */
class EmissorAccessTokenFalso implements EmissorAccessToken {

    @Override
    public String emitir(Usuario usuario) {
        return "access:" + usuario.getId() + ":v" + usuario.getVersaoToken();
    }
}
