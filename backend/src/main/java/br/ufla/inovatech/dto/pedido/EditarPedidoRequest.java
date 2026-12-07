package br.ufla.inovatech.dto.pedido;

import br.ufla.inovatech.service.Sanitizer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record EditarPedidoRequest(
        @NotEmpty
        @Valid
        List<ItemEdicaoRequest> itens,
        //opcional: novo nome do cliente na comanda; nulo ou vazio mantém o atual.
        @Size(max = 100)
        String nomeComanda
) {

    //limpa o nome do cliente e trata o vazio como "sem alteração".
    public EditarPedidoRequest {
        nomeComanda = nomeComanda == null ? null : Sanitizer.texto(nomeComanda);
        if (nomeComanda != null && nomeComanda.isEmpty()) {
            nomeComanda = null;
        }
    }

    public record ItemEdicaoRequest(
            Integer id,
            Integer idPrato,
            @NotNull
            @Min(1)
            Integer quantidade,
            @Size(max = 255)
            String observacao
    ) {
        //limpa a observação do item.
        public ItemEdicaoRequest {
            observacao = observacao == null ? null : Sanitizer.texto(observacao);
        }
    }
}
