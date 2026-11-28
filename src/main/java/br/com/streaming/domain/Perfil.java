package br.com.streaming.domain;

public enum Perfil {
    INFANTIL, ADOLESCENTE, ADULTO;
    public static Perfil daIdade(int idade) {
        if (idade < 12) return INFANTIL;
        if (idade < 18) return ADOLESCENTE;
        return ADULTO;
    }
    public boolean permite(int classificacao, boolean permiteAdulto) {
        return switch (this) {
            case INFANTIL -> classificacao <= 12;
            case ADOLESCENTE -> classificacao <= 16 || permiteAdulto;
            case ADULTO -> true;
        };
    }
}
