package com.cauanicordeiro.minibank.controller;

import com.cauanicordeiro.minibank.dto.ContaResponse;
import com.cauanicordeiro.minibank.dto.CriarContaRequest;
import com.cauanicordeiro.minibank.dto.MovimentacaoResponse;
import com.cauanicordeiro.minibank.dto.OperacaoRequest;
import com.cauanicordeiro.minibank.service.ContaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Endpoints de contas. Controller só traduz HTTP ↔ serviço:
 * recebe JSON, valida (@Valid) e devolve status + JSON. Regra de negócio fica no service.
 */
@RestController
@RequestMapping("/contas")
public class ContaController {

    private final ContaService contaService;

    public ContaController(ContaService contaService) {
        this.contaService = contaService;
    }

    @PostMapping
    public ResponseEntity<ContaResponse> criarConta(@Valid @RequestBody CriarContaRequest requisicao) {
        return ResponseEntity.status(HttpStatus.CREATED).body(contaService.criarConta(requisicao));
    }

    @GetMapping
    public List<ContaResponse> listarContas() {
        return contaService.listarContas();
    }

    @GetMapping("/{id}")
    public ContaResponse buscarConta(@PathVariable Long id) {
        return contaService.buscarConta(id);
    }

    @PostMapping("/{id}/depositos")
    public ResponseEntity<MovimentacaoResponse> depositar(@PathVariable Long id,
                                                          @Valid @RequestBody OperacaoRequest requisicao) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(contaService.depositar(id, requisicao.valor()));
    }

    @PostMapping("/{id}/saques")
    public ResponseEntity<MovimentacaoResponse> sacar(@PathVariable Long id,
                                                      @Valid @RequestBody OperacaoRequest requisicao) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(contaService.sacar(id, requisicao.valor()));
    }

    @GetMapping("/{id}/extrato")
    public List<MovimentacaoResponse> extrato(@PathVariable Long id) {
        return contaService.extrato(id);
    }
}
