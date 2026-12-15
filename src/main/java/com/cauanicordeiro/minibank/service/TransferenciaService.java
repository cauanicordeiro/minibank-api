package com.cauanicordeiro.minibank.service;

import com.cauanicordeiro.minibank.dto.TransferenciaRequest;
import com.cauanicordeiro.minibank.dto.TransferenciaResponse;
import com.cauanicordeiro.minibank.exception.ContaNaoEncontradaException;
import com.cauanicordeiro.minibank.exception.OperacaoInvalidaException;
import com.cauanicordeiro.minibank.exception.SaldoInsuficienteException;
import com.cauanicordeiro.minibank.model.Conta;
import com.cauanicordeiro.minibank.model.Movimentacao;
import com.cauanicordeiro.minibank.model.TipoMovimentacao;
import com.cauanicordeiro.minibank.repository.ContaRepository;
import com.cauanicordeiro.minibank.repository.MovimentacaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Transferência entre contas: o coração do MiniBank.
 *
 * @Transactional garante atomicidade: débito, crédito e as duas
 * movimentações do extrato acontecem juntos — ou nenhum acontece.
 * Nunca existe "debitou mas não creditou".
 */
@Service
public class TransferenciaService {

    private final ContaRepository contaRepository;
    private final MovimentacaoRepository movimentacaoRepository;

    public TransferenciaService(ContaRepository contaRepository,
                                MovimentacaoRepository movimentacaoRepository) {
        this.contaRepository = contaRepository;
        this.movimentacaoRepository = movimentacaoRepository;
    }

    @Transactional
    public TransferenciaResponse transferir(TransferenciaRequest requisicao) {
        if (requisicao.origemId().equals(requisicao.destinoId())) {
            throw new OperacaoInvalidaException("Conta de origem e destino devem ser diferentes");
        }

        // Bloqueia sempre na mesma ordem (menor id primeiro). Sem isso, duas
        // transferências opostas (A→B e B→A) poderiam travar uma à outra (deadlock).
        Conta primeira = buscarComBloqueio(Math.min(requisicao.origemId(), requisicao.destinoId()));
        Conta segunda = buscarComBloqueio(Math.max(requisicao.origemId(), requisicao.destinoId()));
        Conta origem = primeira.getId().equals(requisicao.origemId()) ? primeira : segunda;
        Conta destino = origem == primeira ? segunda : primeira;

        BigDecimal valor = Dinheiro.normalizar(requisicao.valor());
        if (!origem.temSaldoPara(valor)) {
            // Exceção dentro da transação = rollback: nenhum saldo muda.
            throw new SaldoInsuficienteException(origem.getId());
        }

        origem.debitar(valor);
        destino.creditar(valor);
        contaRepository.save(origem);
        contaRepository.save(destino);

        movimentacaoRepository.save(new Movimentacao(
                origem, TipoMovimentacao.TRANSFERENCIA_ENVIADA, valor, origem.getSaldo(),
                "Transferência para a conta " + destino.getId(), destino.getId()));
        movimentacaoRepository.save(new Movimentacao(
                destino, TipoMovimentacao.TRANSFERENCIA_RECEBIDA, valor, destino.getSaldo(),
                "Transferência da conta " + origem.getId(), origem.getId()));

        return new TransferenciaResponse(
                origem.getId(), destino.getId(), valor,
                origem.getSaldo(), destino.getSaldo(), LocalDateTime.now());
    }

    private Conta buscarComBloqueio(Long id) {
        return contaRepository.buscarPorIdComBloqueio(id)
                .orElseThrow(() -> new ContaNaoEncontradaException(id));
    }
}
