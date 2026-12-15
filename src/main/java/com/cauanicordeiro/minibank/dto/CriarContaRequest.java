package com.cauanicordeiro.minibank.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Dados para abrir uma conta. DTO (não a entidade) é o que a API recebe:
 * assim controlamos exatamente o que entra e validamos antes de tocar o banco.
 * CPF validado por formato (11 dígitos, com ou sem pontuação).
 */
public record CriarContaRequest(

        @NotBlank(message = "titular é obrigatório")
        @Size(min = 2, max = 100, message = "titular deve ter entre 2 e 100 caracteres")
        String titular,

        @NotBlank(message = "cpf é obrigatório")
        @Pattern(regexp = "\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}",
                message = "cpf deve ter 11 dígitos (ex.: 529.982.247-25)")
        String cpf,

        @DecimalMin(value = "0.00", message = "saldo inicial não pode ser negativo")
        @Digits(integer = 15, fraction = 2, message = "saldo inicial deve ter no máximo 2 casas decimais")
        BigDecimal saldoInicial
) {
}
