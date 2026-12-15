package com.cauanicordeiro.minibank.exception;

/** Lançada quando uma conta buscada pelo id não existe (HTTP 404). */
public class ContaNaoEncontradaException extends RuntimeException {

    public ContaNaoEncontradaException(Long id) {
        super("Conta não encontrada: id " + id);
    }
}
