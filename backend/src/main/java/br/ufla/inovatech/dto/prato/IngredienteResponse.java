package br.ufla.inovatech.dto.prato;

import java.math.BigDecimal;

public record IngredienteResponse(
    Integer idIngrediente,
    String nome,
    String unidadeMedida,
    BigDecimal quantidade
){}
