package br.ufla.inovatech.dto.estatistica;

public record PratoMaisPedidoResponse (
    Integer idPrato,
    String nome,
    int quantidade
){}
