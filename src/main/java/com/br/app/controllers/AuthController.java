package com.br.app.controllers;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.br.app.dto.LoginRequestDTO;
import com.br.app.dto.LoginResponseDTO;

/**
 * Login com endpoint próprio, como em "Publish an AuthenticationManager bean"
 * da documentação do Spring Security. As demais rotas usam HTTP Basic.
 */
@RestController
public class AuthController {

    private final AuthenticationManager authenticationManager;

    public AuthController(AuthenticationManager authenticationManager) {
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/login")
    public LoginResponseDTO login(@RequestBody LoginRequestDTO request) {
        Authentication authenticationRequest =
            UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password());
        Authentication authenticationResponse =
            this.authenticationManager.authenticate(authenticationRequest);

        String role = authenticationResponse.getAuthorities().stream()
            .map(GrantedAuthority::getAuthority)
            .findFirst()
            .orElse("ROLE_PROFESSOR");

        return new LoginResponseDTO("Login realizado com sucesso", authenticationResponse.getName(), role);
    }
}
