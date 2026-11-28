package com.br.app.dto;

public record LoginResponseDTO(
    String message,
    String username,
    String role
) {}
