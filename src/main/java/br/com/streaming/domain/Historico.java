package br.com.streaming.domain;

import java.time.Instant;

public record Historico(long id, long filmeId, String titulo, Instant assistidoEm) { }
