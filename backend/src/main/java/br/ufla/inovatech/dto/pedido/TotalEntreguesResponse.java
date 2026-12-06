package br.ufla.inovatech.dto.pedido;

import java.math.BigDecimal;

public record TotalEntreguesResponse (
    int quantidadePedidos,
    BigDecimal valorTotal
){}
