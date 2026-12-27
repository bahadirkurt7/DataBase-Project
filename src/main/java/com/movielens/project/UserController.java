// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
class UserController {
    private final UserRepository users;
    private final CurrentUser current;
    private final Pbkdf2PasswordEncoder passwords = new Pbkdf2PasswordEncoder(
            "", 16, 600000, Pbkdf2PasswordEncoder.SecretKeyFactoryAlgorithm.PBKDF2WithHmacSHA256);

    UserController(UserRepository users, CurrentUser current) {
        this.users = users;
        this.current = current;
    }

    record Registration(String username, String password, String displayName, String bio) {}
    record Login(String username, String password) {}
    record Edit(String displayName, String bio) {}
    record Confirmation(String password) {}

    private String username(String raw) {
        String name = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z0-9_]{3,50}") || name.startsWith("ml_small_") || CurrentUser.DEMOS.contains(name)) {
            throw new IllegalArgumentException("3–50 karakterlik bir kullanıcı adı seç. a-z, rakam ve alt çizgi kullan. Örnek hesap adları ayrılmıştır.");
        }
        return name;
    }

    private String text(String raw, int limit, String field) {
        String value = raw == null ? "" : raw.strip();
        if (value.codePointCount(0, value.length()) > limit) {
            throw new IllegalArgumentException(field + " en fazla " + limit + " karakter olabilir.");
        }
        return value.isEmpty() ? null : value;
    }

    private void verify(String password, String hash) {
        if (hash == null || password == null || password.length() > 128 || !passwords.matches(password, hash)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    UserRepository.Profile register(@RequestBody Registration input) throws SQLException {
        String name = username(input.username());
        String password = input.password();
        if (password == null || password.isBlank() || password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("Şifre 8–128 karakter olmalı.");
        }
        String displayName = text(input.displayName(), 100, "Görünen ad");
        String bio = text(input.bio(), 500, "Biyografi");
        var profile = users.create(name, passwords.encode(password), displayName, bio);
        current.select(profile);
        return profile;
    }

    @PostMapping("/login")
    UserRepository.Profile login(@RequestBody Login input) throws SQLException {
        var account = users.find(username(input.username()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        verify(input.password(), account.hash());
        current.select(account.profile());
        return account.profile();
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout() {
        current.logout();
    }

    @GetMapping("/me")
    UserRepository.Profile profile() throws SQLException {
        return current.credentials().profile();
    }

    @PutMapping("/me")
    UserRepository.Profile update(@RequestBody Edit input) throws SQLException {
        var profile = editable().profile();
        String name = text(input.displayName(), 100, "Görünen ad");
        String bio = text(input.bio(), 500, "Biyografi");
        if (!users.update(profile.id(), name, bio)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return profile();
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@RequestBody Confirmation confirmation) throws SQLException {
        var account = editable();
        verify(confirmation.password(), account.hash());
        if (!users.delete(account.profile().id())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        current.logout();
    }

    private UserRepository.Credentials editable() throws SQLException {
        current.viewer();
        var account = current.credentials();
        if (account.profile().demo()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return account;
    }

    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> conflict(SQLIntegrityConstraintViolationException error) throws SQLException {
        return switch (error.getErrorCode()) {
            case 1062 -> Map.of("message", "Bu kullanıcı adı alınmış. Başka bir ad seç.");
            case 1451 -> Map.of("message", "Hesap silinemedi. Önce izleme listelerini, puanlarını ve etiketlerini kaldır.");
            default -> throw error;
        };
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }
}
