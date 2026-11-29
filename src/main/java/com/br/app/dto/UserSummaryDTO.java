package com.br.app.dto;

/** Só id e nome de um usuário: colegas de banca, orientador e coorientador. */
public record UserSummaryDTO(
    Long id,
    String name
) {}
