package br.com.contai.domain.conta.model;

/** O que uma transferência que envolve conta de investimento significa para a pessoa. */
public enum NaturezaDaTransferencia {
    /** De conta comum para investimento. */
    INVESTIMENTO,
    /** De investimento para conta comum. */
    RESGATE;

    /**
     * Nulo entre duas contas comuns e entre dois investimentos, que só existe em dado antigo (ADR 0030): o dinheiro
     * não foi aplicado nem resgatado agora. Recebe os tipos, e não as contas, para quem só tem os tipos (o painel, por
     * exemplo) usar a mesma regra.
     */
    public static NaturezaDaTransferencia entre(TipoConta origem, TipoConta destino) {
        boolean saiuDeInvestimento = origem == TipoConta.INVESTIMENTO;
        boolean entrouEmInvestimento = destino == TipoConta.INVESTIMENTO;
        if (saiuDeInvestimento == entrouEmInvestimento) {
            return null;
        }
        return entrouEmInvestimento ? INVESTIMENTO : RESGATE;
    }
}
