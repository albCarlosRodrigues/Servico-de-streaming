package br.com.streaming.domain;

public enum Plano {
    BASIC(0, 0), STANDARD(1, 2), PREMIUM(2, 4);
    private final int nivel;
    private final int cota;
    Plano(int nivel, int cota) { this.nivel = nivel; this.cota = cota; }
    public int cota() { return cota; }
    public boolean permite(Plano minimo) { return nivel >= minimo.nivel; }
    public boolean inferiorA(Plano outro) { return nivel < outro.nivel; }
}
