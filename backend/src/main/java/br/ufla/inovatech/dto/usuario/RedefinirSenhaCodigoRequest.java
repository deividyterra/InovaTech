package br.ufla.inovatech.dto.usuario;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RedefinirSenhaCodigoRequest(
        @NotBlank
        @Email
        String email,

        @NotBlank
        @Pattern(regexp = "^\\d{6}$", message = "O código deve conter exatamente 6 dígitos")
        String codigo,

        @NotBlank
        @Size(min = 8, max = 20, message = "A senha deve ter entre 8 e 20 caracteres")
        @Pattern(
                regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).*$",
                message = "A senha deve conter letra maiúscula, minúscula, número e caractere especial"
        )
        String novaSenha,

        @NotBlank
        String confirmarSenha
) {
}