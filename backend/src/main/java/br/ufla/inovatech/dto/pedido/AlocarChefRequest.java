package br.ufla.inovatech.dto.pedido;

import jakarta.validation.constraints.NotNull;

public record AlocarChefRequest(
        @NotNull
        Integer idChef
) {}
