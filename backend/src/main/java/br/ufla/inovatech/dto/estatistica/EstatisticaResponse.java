package br.ufla.inovatech.dto.estatistica;

import java.time.LocalDate;
import java.util.List;

public record EstatisticaResponse (
    LocalDate inicio,
    LocalDate fim,
    int totalPedidos,
    Long tempoEsperaMedioSegundos,
    List<PedidosDiaResponse> pedidosPorDia,
    List<PratoMaisPedidoResponse> pratosMaisPedidos
){}
