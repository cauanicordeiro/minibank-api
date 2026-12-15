package com.cauanicordeiro.minibank.exception;

/** CPF já cadastrado em outra conta (HTTP 409). */
public class CpfJaCadastradoException extends RuntimeException {

    public CpfJaCadastradoException() {
        super("Já existe uma conta com este CPF");
    }
}
