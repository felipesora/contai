package br.com.contai.application.lancamento.usecase;

import br.com.contai.application.support.CenarioContas;

/** Monta os casos de uso de transferência para testes de outros pacotes: {@link LancamentosDoUsuario} só é visível aqui. */
public final class TransferenciasDeTeste {

    private TransferenciasDeTeste() {}

    public static EditarTransferenciaUseCase editar(CenarioContas cenario) {
        return new EditarTransferenciaUseCase(
                new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado),
                cenario.contasDoUsuario,
                cenario.lancamentos,
                cenario.recalculador,
                cenario.calendario);
    }

    public static ExcluirTransferenciaUseCase excluir(CenarioContas cenario) {
        return new ExcluirTransferenciaUseCase(
                new LancamentosDoUsuario(cenario.lancamentos, cenario.usuarioLogado),
                cenario.contasDoUsuario,
                cenario.lancamentos,
                cenario.recalculador);
    }
}
