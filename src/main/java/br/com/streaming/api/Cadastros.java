package br.com.streaming.api;

import br.com.streaming.domain.*;
import jakarta.validation.constraints.*;

public final class Cadastros {
    private Cadastros() { }
    public record Assinante(@NotBlank @Size(max=100) String nome, @NotBlank @Size(max=254) String email,
                            @NotBlank @Size(min=8,max=64) String senha, @NotNull @Min(18) @Max(130) Integer idade,
                            @NotNull Plano plano) { }
    public record Convidado(@NotBlank @Size(max=100) String nome, @NotBlank @Size(max=254) String email,
                            @NotBlank @Size(min=8,max=64) String senha, @NotNull @Min(0) @Max(130) Integer idade,
                            boolean permiteAdulto) { }
    public record Migracao(@NotNull Plano plano) { }
    public record UsuarioResposta(long id, long contaId, String nome, String email, int idade, TipoUsuario tipo, Perfil perfil, boolean permiteAdulto) {
        public static UsuarioResposta de(Usuario usuario) {
            return new UsuarioResposta(usuario.id(), usuario.contaId(), usuario.nome(), usuario.email(), usuario.idade(),
                    usuario.tipo(), usuario.perfil(), usuario.permiteAdulto());
        }
    }
}
