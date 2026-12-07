package br.ufla.inovatech.dto.pedido;

import br.ufla.inovatech.service.Sanitizer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SolicitacaoEdicaoRequest(
        @NotBlank
        @Size(max = 500)
        String descricao,
        //opcionais, só na edição: item cujo prato deve ser trocado e o novo prato.
        Integer idItem,
        Integer idPratoNovo,
        //opcional, só na edição: novo nome do cliente na comanda.
        @Size(max = 100)
        String nomeComandaNova
) {
    //limpa a descrição e o novo nome do cliente informados pelo garçom.
    public SolicitacaoEdicaoRequest {
        descricao = Sanitizer.texto(descricao);
        nomeComandaNova = nomeComandaNova == null ? null : Sanitizer.texto(nomeComandaNova);
        if (nomeComandaNova != null && nomeComandaNova.isEmpty()) {
            nomeComandaNova = null;
        }
    }
}
