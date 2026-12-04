package br.ufla.inovatech.dto.pedido;

import java.math.BigDecimal;

public record ItemEntregueResponse (
    Integer id,
    String prato,
    Integer quantidade,
    BigDecimal precoUnitario,
    BigDecimal valor,
    String observacao
){}
