package br.com.contai.application.conta.usecase;

import br.com.contai.domain.conta.model.Conta;
import br.com.contai.domain.conta.repository.ContaRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * A conta volta para a lista e para o saldo disponível. Nada é recalculado: o saldo sempre sai dos
 * lançamentos, e a conta arquivada não recebeu nenhum.
 */
@Service
@Transactional
public class DesarquivarContaUseCase {

    private final ContasDoUsuario contas;
    private final ContaRepository contaRepository;

    public DesarquivarContaUseCase(ContasDoUsuario contas, ContaRepository contaRepository) {
        this.contas = contas;
        this.contaRepository = contaRepository;
    }

    public void executar(UUID contaId) {
        Conta conta = contas.buscar(contaId);
        conta.desarquivar();
        contaRepository.salvar(conta);
    }
}
