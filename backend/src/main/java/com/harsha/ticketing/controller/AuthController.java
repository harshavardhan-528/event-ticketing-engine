package com.harsha.ticketing.controller;

import com.harsha.ticketing.entity.AppUser;
import com.harsha.ticketing.entity.AuditLog;
import com.harsha.ticketing.repository.AuditLogRepository;
import com.harsha.ticketing.repository.UserRepository;
import com.harsha.ticketing.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class AuthController {
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(@RequestBody Map<String, String> body) {
        String email = body.get("email").trim().toLowerCase();
        String name = body.get("name").trim();
        String password = body.get("password");

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Email is already registered"));
        }

        AppUser user = userRepository.save(AppUser.builder()
                .name(name)
                .email(email)
                .password(passwordEncoder.encode(password))
                .role("USER")
                .build());

        auditLogRepository.save(AuditLog.builder()
                .action("REGISTER")
                .userEmail(user.getEmail())
                .details("New user registered: " + user.getName())
                .timestamp(LocalDateTime.now())
                .build());

        String token = jwtService.generateToken(user.getEmail(), user.getName(), user.getRole());
        return ResponseEntity.ok(Map.of(
                "token", token,
                "name", user.getName(),
                "email", user.getEmail(),
                "role", user.getRole()
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<Map<String, String>> login(@RequestBody Map<String, String> body) {
        String email = body.get("email").trim().toLowerCase();
        String password = body.get("password");

        return userRepository.findByEmail(email)
                .filter(u -> passwordEncoder.matches(password, u.getPassword()))
                .map(u -> {
                    auditLogRepository.save(AuditLog.builder()
                            .action("LOGIN")
                            .userEmail(u.getEmail())
                            .details("User signed in (" + u.getRole() + ")")
                            .timestamp(LocalDateTime.now())
                            .build());
                    return ResponseEntity.ok(Map.of(
                            "token", jwtService.generateToken(u.getEmail(), u.getName(), u.getRole()),
                            "name", u.getName(),
                            "email", u.getEmail(),
                            "role", u.getRole()
                    ));
                })
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .body(Map.of("error", "Invalid email or password")));
    }
}
