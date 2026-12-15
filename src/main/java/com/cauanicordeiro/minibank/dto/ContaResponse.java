package com.cauanicordeiro.minibank.dto;

import com.cauanicordeiro.minibank.model.Conta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Visão pública da conta. DTO de saída: expõe só o que a API promete. */
public record ContaResponse(
        Long id,
        String titular,
        String cpf,
        BigDecimal saldo,
        LocalDateTime criadaEm
) {

    public static ContaResponse de(Conta conta) {
        return new ContaResponse(
                conta.getId(),
                conta.getTitular(),
                formatarCpf(conta.getCpf()),
                conta.getSaldo(),
                conta.getCriadaEm());
    }

    private static String formatarCpf(String cpf) {
        return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "."
                + cpf.substring(6, 9) + "-" + cpf.substring(9, 11);
    }
}
