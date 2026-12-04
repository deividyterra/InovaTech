package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.prato.AtualizaRequest;
import br.ufla.inovatech.dto.prato.CadastroRequest;
import br.ufla.inovatech.dto.prato.IngredienteRequest;
import br.ufla.inovatech.dto.prato.IngredienteResponse;
import br.ufla.inovatech.dto.prato.LerResponse;
import br.ufla.inovatech.dto.prato.MenuResponse;
import br.ufla.inovatech.model.Ingrediente;
import br.ufla.inovatech.model.Prato;
import br.ufla.inovatech.model.PratoIngrediente;
import br.ufla.inovatech.repository.IngredienteRepository;
import br.ufla.inovatech.repository.PratoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PratoService {

    private PratoRepository pratoRepository;
    private IngredienteRepository ingredienteRepository;

    //recebe os repositórios de prato e de ingrediente.
    public PratoService(PratoRepository pratoRepository,IngredienteRepository ingredienteRepository){
        this.pratoRepository = pratoRepository;
        this.ingredienteRepository = ingredienteRepository;
    }

    //cria o prato e vincula os ingredientes informados.
    @Transactional
    public LerResponse cadastrar(CadastroRequest request){
        Prato prato = new Prato();
        prato.setNome(request.nome());
        prato.setDescricao(request.descricao());
        prato.setPreco(request.preco());
        vincularIngredientes(prato, request.ingredientes());
        pratoRepository.save(prato);

        return paraResponse(prato);
    }

    //busca um prato ativo pelo id, retornando null se não existir.
    public Prato consultarId(Integer id){
        return pratoRepository.findByIdAndAtivoTrue(id);
    }

    //retorna os dados de um prato ativo ou null se não existir.
    @Transactional(readOnly = true)
    public LerResponse consultarPorId(Integer id){
        Prato prato = consultarId(id);
        return prato != null ? paraResponse(prato) : null;
    }

    //retorna todos os pratos ativos ordenados por nome.
    @Transactional(readOnly = true)
    public List<LerResponse> consultarTodos(){
        List<Prato> pratos = pratoRepository.findByAtivoTrueOrderByNomeAsc();
        List<LerResponse> responses = new ArrayList<>();
        for(Prato p : pratos){
            responses.add(paraResponse(p));
        }
        return responses;
    }

    //retorna o menu com a disponibilidade de cada prato.
    @Transactional(readOnly = true)
    public List<MenuResponse> consultarMenu(){
        List<Prato> pratos = pratoRepository.findByAtivoTrueOrderByNomeAsc();
        List<MenuResponse> responses = new ArrayList<>();
        for(Prato p : pratos){
            responses.add(paraMenuResponse(p));
        }
        return responses;
    }

    //retorna um prato do menu com sua disponibilidade ou null se não existir.
    @Transactional(readOnly = true)
    public MenuResponse consultarMenuPorId(Integer id){
        Prato prato = consultarId(id);
        return prato != null ? paraMenuResponse(prato) : null;
    }

    //altera os dados do prato e substitui seus ingredientes.
    @Transactional
    public LerResponse atualizar(Integer id, AtualizaRequest request){
        Prato prato = consultarId(id);
        if (prato == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Prato não encontrado");
        }

        prato.setNome(request.nome());
        prato.setDescricao(request.descricao());
        prato.setPreco(request.preco());
        vincularIngredientes(prato, request.ingredientes());
        pratoRepository.save(prato);

        return paraResponse(prato);
    }

    //exclui o prato, ou apenas o desativa se ele já estiver em algum pedido.
    @Transactional
    public boolean deletar(Integer id){
        Prato prato = consultarId(id);
        if (prato == null) return false;

        if (pratoRepository.possuiPedidos(id)) {
            prato.setAtivo(false);
            pratoRepository.save(prato);
            return true;
        }

        pratoRepository.delete(prato);
        return true;
    }

    //atualiza os ingredientes do prato, validando se existem e se não estão repetidos.
    private void vincularIngredientes(Prato prato, List<IngredienteRequest> ingredientes){
        Map<Integer, PratoIngrediente> vinculados = new HashMap<>();
        for(PratoIngrediente pi : prato.getIngredientes()){
            vinculados.put(pi.getIngrediente().getId(), pi);
        }

        Set<Integer> informados = new HashSet<>();
        for(IngredienteRequest item : ingredientes){
            if (!informados.add(item.idIngrediente())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingrediente informado mais de uma vez");
            }

            PratoIngrediente vinculo = vinculados.get(item.idIngrediente());
            if (vinculo == null) {
                Ingrediente ingrediente = ingredienteRepository.findById(item.idIngrediente()).orElse(null);
                if (ingrediente == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingrediente não cadastrado");
                }
                vinculo = new PratoIngrediente(prato, ingrediente);
                prato.getIngredientes().add(vinculo);
            }
            vinculo.setQuantidade(item.quantidade());
        }

        prato.getIngredientes().removeIf(pi -> !informados.contains(pi.getIngrediente().getId()));
    }

    //verifica se há estoque de todos os ingredientes para uma unidade do prato.
    private boolean disponivel(Prato prato){
        for(PratoIngrediente pi : prato.getIngredientes()){
            if (pi.getIngrediente().getQuantidadeEstoque().compareTo(pi.getQuantidade()) < 0) {
                return false;
            }
        }
        return true;
    }

    //monta a lista de ingredientes do prato para a resposta.
    private List<IngredienteResponse> paraIngredientesResponse(Prato p){
        List<IngredienteResponse> ingredientes = new ArrayList<>();
        for(PratoIngrediente pi : p.getIngredientes()){
            Ingrediente i = pi.getIngrediente();
            ingredientes.add(new IngredienteResponse(i.getId(), i.getNome(), i.getUnidadeMedida(), pi.getQuantidade()));
        }
        return ingredientes;
    }

    //converte o prato para a resposta da consulta.
    private LerResponse paraResponse(Prato p){
        return new LerResponse(p.getId(), p.getNome(), p.getDescricao(), p.getPreco(), paraIngredientesResponse(p));
    }

    //converte o prato para a resposta do menu.
    private MenuResponse paraMenuResponse(Prato p){
        return new MenuResponse(p.getId(), p.getNome(), p.getDescricao(), p.getPreco(), disponivel(p),
                paraIngredientesResponse(p));
    }

}
