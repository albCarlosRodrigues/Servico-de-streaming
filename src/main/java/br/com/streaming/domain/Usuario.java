package br.com.streaming.domain;

public record Usuario(long id, long contaId, String nome, String email, String senha,
                      int idade, TipoUsuario tipo, boolean permiteAdulto) {
    public Perfil perfil() { return Perfil.daIdade(idade); }
}
