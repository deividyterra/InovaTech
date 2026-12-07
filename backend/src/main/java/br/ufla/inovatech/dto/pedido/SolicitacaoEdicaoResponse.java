package br.ufla.inovatech.dto.pedido;

import java.time.LocalDateTime;

public record SolicitacaoEdicaoResponse (
    Integer id,
    Integer idPedido,
    String tipo,
    String garcom,
    String descricao,
    String status,
    LocalDateTime criadaEm,
    //alteração estruturada pedida pelo garçom (nulos quando ele só descreveu a alteração).
    Integer idItem,
    String pratoAtual,
    Integer idPratoNovo,
    String pratoNovo,
    String nomeComandaAtual,
    String nomeComandaNova
){}
