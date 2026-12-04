package br.ufla.inovatech.dto.prato;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record IngredienteRequest(
        @NotNull
        Integer idIngrediente,

        @NotNull
        @Positive
        @Digits(integer = 7, fraction = 3)
        BigDecimal quantidade
) {
}
