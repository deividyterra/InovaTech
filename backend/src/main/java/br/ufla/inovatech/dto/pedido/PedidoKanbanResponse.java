package br.ufla.inovatech.dto.pedido;

import java.time.LocalDateTime;
import java.util.List;

public record PedidoKanbanResponse (
    Integer id,
    Integer numeroMesa,
    String nomeComanda,
    String garcom,
    String status,
    LocalDateTime criadoEm,
    long tempoEsperaSegundos,
    List<ItemKanbanResponse> itens
){}
