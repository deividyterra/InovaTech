package br.ufla.inovatech.dto.estatistica;

import java.time.LocalDate;

public record PedidosDiaResponse (
    LocalDate dia,
    int quantidade
){}
