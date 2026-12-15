package com.cauanicordeiro.minibank.controller;

import com.cauanicordeiro.minibank.dto.TransferenciaRequest;
import com.cauanicordeiro.minibank.dto.TransferenciaResponse;
import com.cauanicordeiro.minibank.service.TransferenciaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/transferencias")
public class TransferenciaController {

    private final TransferenciaService transferenciaService;

    public TransferenciaController(TransferenciaService transferenciaService) {
        this.transferenciaService = transferenciaService;
    }

    @PostMapping
    public ResponseEntity<TransferenciaResponse> transferir(
            @Valid @RequestBody TransferenciaRequest requisicao) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(transferenciaService.transferir(requisicao));
    }
}
