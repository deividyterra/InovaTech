package br.ufla.inovatech.dto.prato;

import java.math.BigDecimal;
import java.util.List;

public record LerResponse (
    Integer id,
    String nome,
    String descricao,
    BigDecimal preco,
    List<IngredienteResponse> ingredientes
){}
