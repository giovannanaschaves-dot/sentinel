package com.querytel.sentinel.dto;

import com.querytel.sentinel.model.Analista;

public record AnalistaResponse(Long id, String nome, String email) {

    public static AnalistaResponse de(Analista analista) {
        return new AnalistaResponse(analista.getId(), analista.getNome(), analista.getEmail());
    }
}
