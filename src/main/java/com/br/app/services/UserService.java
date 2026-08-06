package com.br.app.services;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.br.app.entities.User;

@Service
public class UserService {

    private final Map<Long, User> users = new ConcurrentHashMap<>();
    private final AtomicLong idSequence = new AtomicLong(1);
    private final PasswordEncoder passwordEncoder;

    public UserService(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
        seedMockUsers();
    }

    public List<User> findAll() {
        return new ArrayList<>(users.values());
    }

    public User findById(Long id) {
        User user = users.get(id);
        if (user == null) {
            throw new RuntimeException("Usuário não encontrado: " + id);
        }
        return user;
    }

    public User findByEmail(String email) {
        return users.values().stream()
            .filter(user -> user.getEmail().equalsIgnoreCase(email))
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Usuário não encontrado: " + email));
    }

    public User create(User user) {
        if (existsByEmail(user.getEmail())) {
            throw new RuntimeException("E-mail já cadastrado: " + user.getEmail());
        }

        Long id = idSequence.getAndIncrement();
        String now = LocalDateTime.now().toString();

        user.setId(id);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        users.put(id, user);
        return user;
    }

    public User update(Long id, User user) {
        User existUser = findById(id);

        existUser.setName(user.getName());
        existUser.setEmail(user.getEmail());
        existUser.setUpdatedAt(LocalDateTime.now().toString());

        users.put(id, existUser);
        return existUser;
    }

    public void delete(Long id) {
        User existUser = findById(id);
        users.remove(existUser.getId());
    }

    private boolean existsByEmail(String email) {
        return users.values().stream()
            .anyMatch(user -> user.getEmail().equalsIgnoreCase(email));
    }

    private void seedMockUsers() {
        create(User.builder()
            .name("matheus.oliveira")
            .email("matheus.oliveira@hotmail.com")
            .password("alterar@4321")
            .role("ADMIN")
            .build());

        create(User.builder()
            .name("Usuario")
            .email("user@email.com")
            .password("123456")
            .role("USER")
            .build());
    }
}
