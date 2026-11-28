package br.com.streaming.api;

import br.com.streaming.service.ContaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;

@RestController
@RequestMapping("/api")
public class ContaController {
    private final ContaService contas;
    public ContaController(ContaService contas) { this.contas = contas; }
    @PostMapping("/contas") @ResponseStatus(HttpStatus.CREATED)
    public Cadastros.UsuarioResposta cadastrar(@Valid @RequestBody Cadastros.Assinante dados) { return Cadastros.UsuarioResposta.de(contas.cadastrar(dados)); }
    @GetMapping("/usuarios/me")
    public Cadastros.UsuarioResposta atual(Principal principal) { return Cadastros.UsuarioResposta.de(contas.atual(principal.getName())); }
    @PostMapping("/conta/usuarios") @ResponseStatus(HttpStatus.CREATED)
    public Cadastros.UsuarioResposta adicionar(Principal principal, @Valid @RequestBody Cadastros.Convidado dados) {
        return Cadastros.UsuarioResposta.de(contas.adicionar(principal.getName(), dados));
    }
    @DeleteMapping("/conta/usuarios/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(Principal principal, @PathVariable long id) { contas.remover(principal.getName(), id); }
    @GetMapping("/conta/cota")
    public ContaService.Cota cota(Principal principal) { return contas.cota(principal.getName()); }
    @PutMapping("/conta/plano")
    public br.com.streaming.domain.Conta migrar(Principal principal, @Valid @RequestBody Cadastros.Migracao dados) {
        return contas.migrar(principal.getName(), dados.plano());
    }
    @DeleteMapping("/conta") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(Principal principal) { contas.excluir(principal.getName()); }
}
