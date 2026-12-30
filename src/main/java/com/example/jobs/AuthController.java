package com.example.jobs;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/auth")
@ConditionalOnWebApplication
public class AuthController {
    record Credentials(@NotBlank @Email String email, @Size(min = 8, max = 72) @NotNull String password) {}

    private final JdbcClient db;
    private final BCryptPasswordEncoder passwords;
    private final JwtEncoder jwt;
    @Value("${admin.email}") String adminEmail;
    @Value("${admin.password}") String adminPassword;

    AuthController(JdbcClient db, BCryptPasswordEncoder passwords, JwtEncoder jwt) {
        this.db = db; this.passwords = passwords; this.jwt = jwt;
    }

    private void create(String email, String password, String role) {
        db.sql("insert into users(email, password_hash, role) values (?,?,?)")
          .params(email.toLowerCase(), passwords.encode(password), role).update();
    }

    @EventListener(ApplicationReadyEvent.class)
    void createAdmin() {
        if (adminEmail.isBlank() || adminPassword.isBlank()) return;
        try { create(adminEmail, adminPassword, "ADMIN"); } catch (DuplicateKeyException ignored) {}
    }

    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody Credentials c) {
        try { create(c.email(), c.password(), "USER"); }
        catch (DuplicateKeyException e) { throw new ResponseStatusException(HttpStatus.CONFLICT, "Email taken"); }
    }

    @PostMapping("/login")
    Map<String, Object> login(@Valid @RequestBody Credentials c) {
        var rows = db.sql("select * from users where email = ?").param(c.email().toLowerCase()).query().listOfRows();
        if (rows.isEmpty() || !passwords.matches(c.password(), (String) rows.get(0).get("password_hash")))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var user = rows.get(0);
        var claims = JwtClaimsSet.builder().subject(user.get("id").toString())
            .claim("role", user.get("role")).expiresAt(Instant.now().plusSeconds(3600)).build();
        var token = jwt.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
        return Map.of("token", token.getTokenValue(), "role", user.get("role"));
    }
}
