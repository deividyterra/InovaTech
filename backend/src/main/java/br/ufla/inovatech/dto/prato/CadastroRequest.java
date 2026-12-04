package br.ufla.inovatech.dto.prato;

import br.ufla.inovatech.model.Prato;
import br.ufla.inovatech.service.Sanitizer;
import br.ufla.inovatech.validacao.Unico;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CadastroRequest(
        @NotBlank
        @Size(max = 100)
        @Unico(entidade = Prato.class, campo = "nome", message = "Prato já cadastrado")
        String nome,

        @Size(max = 500)
        String descricao,

        @NotNull
        @Positive
        @Digits(integer = 8, fraction = 2)
        BigDecimal preco,

        @NotEmpty(message = "O prato deve ter pelo menos um ingrediente")
        List<@Valid @NotNull IngredienteRequest> ingredientes
) {
    //limpa o nome e a descrição recebidos no cadastro.
    public CadastroRequest {
        nome = Sanitizer.texto(nome);
        descricao = (descricao == null || descricao.isBlank()) ? null : Sanitizer.texto(descricao);
    }
}
