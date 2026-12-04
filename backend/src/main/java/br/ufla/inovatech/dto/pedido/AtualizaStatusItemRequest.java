package br.ufla.inovatech.dto.pedido;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AtualizaStatusItemRequest(
        @NotBlank
        @Pattern(
                regexp = "^(EM_PREPARO|PRONTO)$",
                message = "Status inválido"
        )
        String status
) {
    //padroniza o status recebido em maiúsculas.
    public AtualizaStatusItemRequest {
        status = status == null ? null : status.trim().toUpperCase();
    }
}
