package br.ufla.inovatech.dto.ingrediente;

import br.ufla.inovatech.model.Ingrediente;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.validacao.Unico;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AtualizaRequest(
        @NotBlank
        @Size(max = 100)
        @Unico(entidade = Ingrediente.class, campo = "nome", message = "Ingrediente já cadastrado")
        String nome,

        @NotBlank
        @Pattern(
                regexp = "^(KG|G|L|ML|UN)$",
                message = "Unidade de medida inválida"
        )
        String unidadeMedida,

        @NotNull
        @PositiveOrZero
        @Digits(integer = 7, fraction = 3)
        BigDecimal quantidadeEstoque
) {
    //limpa o nome e padroniza a unidade de medida em maiúsculas.
    public AtualizaRequest {
        nome = Sanitizer.texto(nome);
        unidadeMedida = unidadeMedida == null ? null : unidadeMedida.trim().toUpperCase();
    }
}
