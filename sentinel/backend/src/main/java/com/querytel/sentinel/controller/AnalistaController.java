package com.querytel.sentinel.controller;

import com.querytel.sentinel.dto.AnalistaRequest;
import com.querytel.sentinel.dto.AnalistaResponse;
import com.querytel.sentinel.service.AnalistaService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/analistas")
public class AnalistaController {

    private final AnalistaService service;

    public AnalistaController(AnalistaService service) {
        this.service = service;
    }

    @GetMapping
    public List<AnalistaResponse> listar() {
        return service.listar().stream().map(AnalistaResponse::de).toList();
    }

    @GetMapping("/{id}")
    public AnalistaResponse buscarPorId(@PathVariable Long id) {
        return AnalistaResponse.de(service.buscarPorId(id));
    }

    @PostMapping
    public ResponseEntity<AnalistaResponse> criar(@Valid @RequestBody AnalistaRequest request) {
        AnalistaResponse resposta = AnalistaResponse.de(service.criar(request));
        var local = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(resposta.id())
                .toUri();
        return ResponseEntity.created(local).body(resposta);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
