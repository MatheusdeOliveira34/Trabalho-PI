package com.br.app.controllers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.test.web.servlet.MockMvc;

import com.br.app.config.SecurityConfig;

/** Teste simples de autenticação, com um usuário em memória. */
@WebMvcTest(AuthController.class)
@Import({ SecurityConfig.class, AuthControllerTest.TestUsers.class })
class AuthControllerTest {

    @TestConfiguration
    static class TestUsers {
        @Bean
        UserDetailsService userDetailsService(PasswordEncoder passwordEncoder) {
            return new InMemoryUserDetailsManager(
                User.withUsername("professor@teste.com")
                    .password(passwordEncoder.encode("123"))
                    .roles("PROFESSOR")
                    .build()
            );
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void loginComSenhaCertaDevolveOPapel() throws Exception {
        mockMvc.perform(post("/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"professor@teste.com\",\"password\":\"123\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value("professor@teste.com"))
            .andExpect(jsonPath("$.role").value("ROLE_PROFESSOR"));
    }

    @Test
    void loginComSenhaErradaDevolve401() throws Exception {
        mockMvc.perform(post("/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"professor@teste.com\",\"password\":\"errada\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void rotaProtegidaSemLoginDevolve401() throws Exception {
        mockMvc.perform(get("/appointments"))
            .andExpect(status().isUnauthorized());
    }
}
