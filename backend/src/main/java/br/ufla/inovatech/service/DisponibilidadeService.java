package br.ufla.inovatech.service;

import br.ufla.inovatech.model.Ingrediente;
import br.ufla.inovatech.model.Prato;
import br.ufla.inovatech.model.PratoIngrediente;
import br.ufla.inovatech.repository.IngredienteRepository;
import br.ufla.inovatech.repository.PratoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

//verifica a disponibilidade dos itens do pedido (RF-013) e mantém o estoque de ingredientes em dia
//quando um pedido é cadastrado (RN27), editado (RN36) ou excluído.
@Service
public class DisponibilidadeService {

    private final IngredienteRepository ingredienteRepository;
    private final PratoRepository pratoRepository;

    //recebe os repositórios de ingredientes e pratos usados na verificação.
    public DisponibilidadeService(IngredienteRepository ingredienteRepository, PratoRepository pratoRepository) {
        this.ingredienteRepository = ingredienteRepository;
        this.pratoRepository = pratoRepository;
    }

    //compara a quantidade pedida de cada prato antes e depois da operação (mapas id do prato -> quantidade).
    //os pratos que aumentaram precisam estar ativos e ter ingredientes suficientes no estoque (RN29 e RN30);
    //se algum não puder ser atendido, lança 409 com a mensagem de recusa e os itens indisponíveis, sem mexer
    //no estoque. Caso contrário, desconta os ingredientes a mais e devolve os que sobraram.
    //roda na transação de quem chamou, pois os ingredientes ficam bloqueados até ela terminar.
    @Transactional(propagation = Propagation.MANDATORY)
    public void ajustarEstoque(Map<Integer, Integer> antes, Map<Integer, Integer> depois, String mensagemRecusa) {
        Map<Integer, Integer> diferencaPorPrato = new LinkedHashMap<>();
        for (Map.Entry<Integer, Integer> prato : depois.entrySet()) {
            diferencaPorPrato.merge(prato.getKey(), prato.getValue(), Integer::sum);
        }
        for (Map.Entry<Integer, Integer> prato : antes.entrySet()) {
            diferencaPorPrato.merge(prato.getKey(), -prato.getValue(), Integer::sum);
        }
        diferencaPorPrato.values().removeIf(diferenca -> diferenca == 0);
        if (diferencaPorPrato.isEmpty()) {
            return;
        }

        // o bloqueio vem antes de ler os ingredientes dos pratos, para que o estoque lido seja o atual
        Map<Integer, Ingrediente> estoque = new HashMap<>();
        for (Ingrediente ingrediente : ingredienteRepository.bloquearDosPratos(diferencaPorPrato.keySet())) {
            estoque.put(ingrediente.getId(), ingrediente);
        }
        Map<Integer, Prato> pratos = new HashMap<>();
        for (Prato prato : pratoRepository.findAllById(diferencaPorPrato.keySet())) {
            pratos.put(prato.getId(), prato);
        }

        Map<Integer, BigDecimal> diferencaPorIngrediente = somarIngredientes(diferencaPorPrato, pratos);
        Set<Integer> emFalta = ingredientesEmFalta(diferencaPorIngrediente, estoque);
        List<String> indisponiveis = itensIndisponiveis(diferencaPorPrato, pratos, emFalta);
        if (!indisponiveis.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    mensagemRecusa + " Itens indisponíveis: " + String.join("; ", indisponiveis) + ".");
        }

        LocalDateTime agora = LocalDateTime.now();
        for (Map.Entry<Integer, BigDecimal> diferenca : diferencaPorIngrediente.entrySet()) {
            Ingrediente ingrediente = estoque.get(diferenca.getKey());
            if (ingrediente == null || diferenca.getValue().signum() == 0) {
                continue;
            }
            ingrediente.setQuantidadeEstoque(ingrediente.getQuantidadeEstoque().subtract(diferenca.getValue()));
            ingrediente.setAtualizadoEm(agora);
        }
        ingredienteRepository.saveAll(estoque.values());
    }

    //soma, para cada ingrediente, a quantidade usada no prato vezes a diferença pedida do prato (RN30).
    private Map<Integer, BigDecimal> somarIngredientes(Map<Integer, Integer> diferencaPorPrato, Map<Integer, Prato> pratos) {
        Map<Integer, BigDecimal> diferencaPorIngrediente = new HashMap<>();
        for (Map.Entry<Integer, Integer> diferenca : diferencaPorPrato.entrySet()) {
            Prato prato = pratos.get(diferenca.getKey());
            if (prato == null) {
                continue;
            }
            for (PratoIngrediente usado : prato.getIngredientes()) {
                BigDecimal quantidade = usado.getQuantidade().multiply(BigDecimal.valueOf(diferenca.getValue()));
                diferencaPorIngrediente.merge(usado.getIngrediente().getId(), quantidade, BigDecimal::add);
            }
        }
        return diferencaPorIngrediente;
    }

    //retorna os ingredientes cuja quantidade a descontar é maior que a disponível no estoque.
    private Set<Integer> ingredientesEmFalta(Map<Integer, BigDecimal> diferencaPorIngrediente, Map<Integer, Ingrediente> estoque) {
        Set<Integer> emFalta = new HashSet<>();
        for (Map.Entry<Integer, BigDecimal> diferenca : diferencaPorIngrediente.entrySet()) {
            Ingrediente ingrediente = estoque.get(diferenca.getKey());
            BigDecimal disponivel = ingrediente != null ? ingrediente.getQuantidadeEstoque() : BigDecimal.ZERO;
            if (diferenca.getValue().compareTo(disponivel) > 0) {
                emFalta.add(diferenca.getKey());
            }
        }
        return emFalta;
    }

    //descreve cada prato acrescentado que não pode ser atendido: indisponível no menu ou sem ingredientes suficientes.
    private List<String> itensIndisponiveis(Map<Integer, Integer> diferencaPorPrato, Map<Integer, Prato> pratos, Set<Integer> emFalta) {
        List<String> indisponiveis = new ArrayList<>();
        for (Map.Entry<Integer, Integer> diferenca : diferencaPorPrato.entrySet()) {
            Prato prato = pratos.get(diferenca.getKey());
            if (prato == null || diferenca.getValue() <= 0) {
                continue;
            }
            if (Boolean.FALSE.equals(prato.getAtivo())) {
                indisponiveis.add(prato.getNome() + " (prato indisponível)");
                continue;
            }
            List<String> faltantes = new ArrayList<>();
            for (PratoIngrediente usado : prato.getIngredientes()) {
                if (emFalta.contains(usado.getIngrediente().getId())) {
                    faltantes.add(usado.getIngrediente().getNome());
                }
            }
            if (!faltantes.isEmpty()) {
                indisponiveis.add(prato.getNome() + " (estoque insuficiente de " + String.join(", ", faltantes) + ")");
            }
        }
        return indisponiveis;
    }
}
