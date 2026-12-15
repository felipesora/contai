package br.com.contai.application.conta.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** A conta arquivada some das listas e do saldo disponível, mas o histórico de lançamentos continua. */
@Service
@Transactional
public class ArquivarContaUseCase {

    private final ContasDoUsuario contas;
    private final ContaRepository contaRepository;

    public ArquivarContaUseCase(ContasDoUsuario contas, ContaRepository contaRepository) {
        this.contas = contas;
        this.contaRepository = contaRepository;
    }

    public void executar(UUID contaId) {
        Conta conta = contas.buscar(contaId);
        conta.arquivar();
        contaRepository.salvar(conta);
    }
}
