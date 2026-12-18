package br.com.contai.domain.conta.model;

public enum TipoConta {
    CORRENTE,
    POUPANCA,
    DINHEIRO,
    INVESTIMENTO;

    /**
     * Uma transferência é investimento quando sai de uma conta comum e entra numa de investimento. O resgate (o
     * contrário) e a transferência entre duas contas de investimento não são: o dinheiro não foi aplicado agora.
     * Recebe os tipos, e não as contas, para quem só tem os tipos (o painel, por exemplo) usar a mesma regra.
     */
    public static boolean eInvestimento(TipoConta origem, TipoConta destino) {
        return origem != INVESTIMENTO && destino == INVESTIMENTO;
    }
}
