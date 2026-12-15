package com.cauanicordeiro.minibank.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/** Dados de uma transferência entre duas contas. */
public record TransferenciaRequest(

        @NotNull(message = "origemId é obrigatório")
        Long origemId,

        @NotNull(message = "destinoId é obrigatório")
        Long destinoId,

        @NotNull(message = "valor é obrigatório")
        @Positive(message = "valor deve ser maior que zero")
        @Digits(integer = 15, fraction = 2, message = "valor deve ter no máximo 2 casas decimais")
        BigDecimal valor
) {
}
