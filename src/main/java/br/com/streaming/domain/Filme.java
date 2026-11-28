package br.com.streaming.domain;

public record Filme(long id, String titulo, String genero, int classificacao, Plano planoMinimo, int duracaoSegundos) { }
