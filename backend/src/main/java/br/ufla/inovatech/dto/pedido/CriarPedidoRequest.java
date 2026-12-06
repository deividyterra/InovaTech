package br.ufla.inovatech.dto.pedido;

import br.ufla.inovatech.service.Sanitizer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CriarPedidoRequest(
        @Positive
        Integer numeroMesa,
        @Size(max = 100)
        String nomeComanda,
        @NotEmpty
        @Valid
        List<ItemPedidoRequest> itens
) {
    public CriarPedidoRequest {
        nomeComanda = nomeComanda == null ? null : Sanitizer.texto(nomeComanda);
    }

    public record ItemPedidoRequest(
            @NotNull
            Integer idPrato,
            @NotNull
            @Min(1)
            Integer quantidade,
            @Size(max = 255)
            String observacao
    ) {
        public ItemPedidoRequest {
            observacao = observacao == null ? null : Sanitizer.texto(observacao);
        }
    }
}