package br.ufla.inovatech.dto.pedido;

import br.ufla.inovatech.service.Sanitizer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

//lista completa de como os itens do pedido devem ficar após a edição feita pelo Gestor de Pedidos.
public record EditarPedidoRequest(
        @NotEmpty
        @Valid
        List<ItemEdicaoRequest> itens
) {

    //item com id altera um item existente; item sem id é um novo item do prato informado.
    //itens existentes que não forem enviados são removidos do pedido.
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
