package br.ufla.inovatech.dto.pedido;

//chef de cozinha disponível para receber itens do pedido.
public record ChefResponse (
    Integer id,
    String nome
){}
