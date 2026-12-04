package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.estatistica.EstatisticaResponse;
import br.ufla.inovatech.dto.estatistica.PedidosDiaResponse;
import br.ufla.inovatech.dto.estatistica.PratoMaisPedidoResponse;
import br.ufla.inovatech.model.ItemPedido;
import br.ufla.inovatech.model.Pedido;
import br.ufla.inovatech.repository.PedidoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EstatisticaService {

    private static final int DIAS_PADRAO = 30;

    private PedidoRepository pedidoRepository;

    //recebe o repositório de pedidos usado nos cálculos.
    public EstatisticaService(PedidoRepository pedidoRepository){
        this.pedidoRepository = pedidoRepository;
    }

    //calcula os indicadores dos pedidos encerrados no período, usando os últimos 30 dias quando nenhum é informado.
    @Transactional(readOnly = true)
    public EstatisticaResponse consultar(LocalDate inicio, LocalDate fim){
        if (fim == null) {
            fim = LocalDate.now();
        }
        if (inicio == null) {
            inicio = fim.minusDays(DIAS_PADRAO - 1);
        }
        if (inicio.isAfter(fim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A data inicial não pode ser depois da data final");
        }

        List<Pedido> pedidos = pedidoRepository.buscarPorStatusNoPeriodo("ENCERRADO", inicio.atStartOfDay(),
                fim.plusDays(1).atStartOfDay());

        return new EstatisticaResponse(inicio, fim, pedidos.size(), tempoEsperaMedio(pedidos),
                pedidosPorDia(pedidos, inicio, fim), pratosMaisPedidos(pedidos));
    }

    //calcula a média, em segundos, do tempo entre o registro e a entrega dos pedidos.
    private Long tempoEsperaMedio(List<Pedido> pedidos){
        long total = 0;
        int quantidade = 0;
        for(Pedido p : pedidos){
            if (p.getEntregueEm() != null) {
                total += Duration.between(p.getCriadoEm(), p.getEntregueEm()).getSeconds();
                quantidade++;
            }
        }
        return quantidade > 0 ? total / quantidade : null;
    }

    //conta os pedidos de cada dia do período, incluindo os dias sem pedidos.
    private List<PedidosDiaResponse> pedidosPorDia(List<Pedido> pedidos, LocalDate inicio, LocalDate fim){
        Map<LocalDate, Integer> porDia = new LinkedHashMap<>();
        for(LocalDate dia = inicio; !dia.isAfter(fim); dia = dia.plusDays(1)){
            porDia.put(dia, 0);
        }
        for(Pedido p : pedidos){
            porDia.merge(p.getCriadoEm().toLocalDate(), 1, Integer::sum);
        }

        List<PedidosDiaResponse> responses = new ArrayList<>();
        for(Map.Entry<LocalDate, Integer> dia : porDia.entrySet()){
            responses.add(new PedidosDiaResponse(dia.getKey(), dia.getValue()));
        }
        return responses;
    }

    //soma a quantidade pedida de cada prato e ordena do mais pedido para o menos pedido.
    private List<PratoMaisPedidoResponse> pratosMaisPedidos(List<Pedido> pedidos){
        Map<Integer, Integer> quantidades = new HashMap<>();
        Map<Integer, String> nomes = new HashMap<>();
        for(Pedido p : pedidos){
            for(ItemPedido i : p.getItens()){
                quantidades.merge(i.getPrato().getId(), i.getQuantidade(), Integer::sum);
                nomes.put(i.getPrato().getId(), i.getPrato().getNome());
            }
        }

        List<PratoMaisPedidoResponse> ranking = new ArrayList<>();
        for(Map.Entry<Integer, Integer> prato : quantidades.entrySet()){
            ranking.add(new PratoMaisPedidoResponse(prato.getKey(), nomes.get(prato.getKey()), prato.getValue()));
        }
        ranking.sort(Comparator.comparingInt(PratoMaisPedidoResponse::quantidade).reversed()
                .thenComparing(PratoMaisPedidoResponse::nome));
        return ranking;
    }

}
