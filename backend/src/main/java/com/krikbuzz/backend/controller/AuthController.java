package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.security.JwtUtil;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtUtil jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtUtil jwt) {
        this.users = users; this.encoder = encoder; this.jwt = jwt;
    }

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody Map<String, String> body) {
        String email = body.getOrDefault("email", "").trim().toLowerCase();
        String password = body.getOrDefault("password", "");
        String name = body.getOrDefault("name", "Fan").trim();
        if (email.isEmpty() || password.length() < 4) return ResponseEntity.badRequest().body(Map.of("error", "Valid email and password required"));
        if (users.existsByEmail(email)) return ResponseEntity.status(409).body(Map.of("error", "Email already registered"));
        User u = new User();
        u.setEmail(email); u.setName(name); u.setRole("FAN"); u.setPasswordHash(encoder.encode(password));
        users.save(u);
        String token = jwt.generateToken(u.getId(), u.getEmail(), u.getRole(), u.getName());
        return ResponseEntity.ok(Map.of("token", token, "user", Map.of("id", u.getId(), "email", u.getEmail(), "name", u.getName(), "role", u.getRole())));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String, String> body) {
        String email = body.getOrDefault("email", "").trim().toLowerCase();
        String password = body.getOrDefault("password", "");
        var opt = users.findByEmail(email);
        if (opt.isEmpty() || !encoder.matches(password, opt.get().getPasswordHash())) return ResponseEntity.status(401).body(Map.of("error", "Invalid credentials"));
        User u = opt.get();
        String token = jwt.generateToken(u.getId(), u.getEmail(), u.getRole(), u.getName());
        return ResponseEntity.ok(Map.of("token", token, "user", Map.of("id", u.getId(), "email", u.getEmail(), "name", u.getName(), "role", u.getRole())));
    }
}
