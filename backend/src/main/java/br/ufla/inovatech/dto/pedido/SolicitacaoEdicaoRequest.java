package br.ufla.inovatech.dto.pedido;

import br.ufla.inovatech.service.Sanitizer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitacaoEdicaoRequest(
        @NotBlank
        @Size(max = 500)
        String descricao
) {
    //limpa a descrição da alteração pedida pelo garçom.
    public SolicitacaoEdicaoRequest {
        descricao = Sanitizer.texto(descricao);
    }
}
