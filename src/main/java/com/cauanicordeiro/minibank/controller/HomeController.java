package com.cauanicordeiro.minibank.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Raiz da API: confirma rapidamente que o serviço está no ar. */
@RestController
public class HomeController {

    @GetMapping("/health")
    public Map<String, String> home() {
        return Map.of("status", "ok", "service", "minibank-api");
    }
}
