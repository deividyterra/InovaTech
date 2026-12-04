    package br.ufla.inovatech.dto.usuario;

import br.ufla.inovatech.service.Sanitizer;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SolicitarCodigoRequest(
        @NotBlank
        @Email
        String email
) {
    public SolicitarCodigoRequest {
        email = Sanitizer.email(email);
    }
}