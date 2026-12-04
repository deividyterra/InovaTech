package br.ufla.inovatech.dto.prato;

import java.math.BigDecimal;
import java.util.List;

public record MenuResponse (
    Integer id,
    String nome,
    String descricao,
    BigDecimal preco,
    boolean disponivel,
    List<IngredienteResponse> ingredientes
){}
