package br.ufla.inovatech.service;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration
@EnableScheduling
public class ConfirmacaoPedidoAgendador {

    private final PedidoService pedidoService;

    //recebe o serviço que confirma os pedidos.
    public ConfirmacaoPedidoAgendador(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    //confere a cada segundo se algum pedido terminou o Tempo de Confirmação e deve seguir para a cozinha.
    @Scheduled(fixedDelay = 1000)
    public void confirmarPedidos() {
        pedidoService.confirmarPedidosExpirados();
    }
}
