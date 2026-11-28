package br.com.streaming.api;

import br.com.streaming.domain.Historico;
import br.com.streaming.service.ConteudoService;
import br.com.streaming.service.ReproducaoService;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ConteudoController {
    private final ConteudoService conteudo;
    private final ReproducaoService reproducao;
    public ConteudoController(ConteudoService conteudo, ReproducaoService reproducao) { this.conteudo = conteudo; this.reproducao = reproducao; }
    @GetMapping("/filmes")
    public List<Map<String,String>> filmes(Principal principal) { return conteudo.catalogo(principal.getName()); }
    @PostMapping("/filmes/{id}/assistir")
    public Assistido assistir(Principal principal, @PathVariable long id) {
        return new Assistido("Filme assistido com sucesso.", reproducao.assistir(principal.getName(), id));
    }
    @GetMapping("/historico")
    public List<Historico> historico(Principal principal) { return conteudo.historico(principal.getName()); }
    public record Assistido(String mensagem, Historico registro) { }
}
