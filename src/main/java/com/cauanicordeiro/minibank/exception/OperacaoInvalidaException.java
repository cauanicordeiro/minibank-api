package com.cauanicordeiro.minibank.exception;

/** Operação inválida por regra de negócio, ex.: transferir para a própria conta (HTTP 400). */
public class OperacaoInvalidaException extends RuntimeException {

    public OperacaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}
