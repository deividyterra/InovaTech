package br.ufla.inovatech.dto.pedido;

import jakarta.validation.constraints.NotNull;

//chef de cozinha que vai preparar o item do pedido.
public record AlocarChefRequest(
        @NotNull
        Integer idChef
) {}
