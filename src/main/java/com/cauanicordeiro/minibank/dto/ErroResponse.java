package com.cauanicordeiro.minibank.dto;

import java.time.LocalDateTime;

/** Formato único de erro da API: status HTTP, mensagem legível e momento do erro. */
public record ErroResponse(
        int status,
        String mensagem,
        LocalDateTime timestamp
) {
}
