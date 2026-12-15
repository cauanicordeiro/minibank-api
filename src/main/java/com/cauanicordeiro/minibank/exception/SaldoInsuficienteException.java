package com.cauanicordeiro.minibank.exception;

/**
 * Saldo insuficiente para saque/transferência (HTTP 422).
 * É RuntimeException de propósito: o Spring faz rollback da transação
 * automaticamente quando uma exceção não-checada escapa do método.
 */
public class SaldoInsuficienteException extends RuntimeException {

    public SaldoInsuficienteException(Long contaId) {
        super("Saldo insuficiente na conta " + contaId);
    }
}
