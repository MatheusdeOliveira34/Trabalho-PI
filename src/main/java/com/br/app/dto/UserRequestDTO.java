package com.br.app.dto;

import jakarta.validation.constraints.NotBlank;

public record UserRequestDTO(
    @NotBlank(message = "Informe o nome") String name,
    @NotBlank(message = "Informe o e-mail") String email,
    @NotBlank(message = "Informe a senha") String password
) {}
