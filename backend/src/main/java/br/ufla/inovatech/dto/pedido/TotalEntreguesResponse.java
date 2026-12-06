package br.ufla.inovatech.dto.pedido;

import java.math.BigDecimal;

//quantidade de pedidos entregues encontrados no filtro do caixa e a soma dos seus valores totais.
public record TotalEntreguesResponse (
    int quantidadePedidos,
    BigDecimal valorTotal
){}
