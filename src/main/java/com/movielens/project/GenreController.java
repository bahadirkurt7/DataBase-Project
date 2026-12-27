// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class GenreController {
    private final GenreRepository genres;

    GenreController(GenreRepository genres) {
        this.genres = genres;
    }

    record Input(String name, String description, int displayOrder, Boolean active) {
        Input validated() {
            String title = name == null ? "" : name.strip();
            String note = description == null ? "" : description.strip();
            if (title.isBlank() || title.codePointCount(0, title.length()) > 80) {
                throw new IllegalArgumentException("Tür adı 1–80 karakter olmalı.");
            }
            if (note.codePointCount(0, note.length()) > 400) {
                throw new IllegalArgumentException("Açıklama en fazla 400 karakter olabilir.");
            }
            if (displayOrder < 0 || displayOrder > 65535) {
                throw new IllegalArgumentException("Sıra 0–65535 arasında olmalı.");
            }
            return new Input(title, note.isEmpty() ? null : note, displayOrder, active == null || active);
        }
    }

    @GetMapping("/genres")
    List<GenreRepository.Genre> all() throws SQLException {
        return genres.all();
    }

    @PostMapping("/genres")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> create(@RequestBody Input input) throws SQLException {
        long id = genres.create(input.validated());
        return Map.of("id", id);
    }

    @PutMapping("/genres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @RequestBody Input input) throws SQLException {
        if (!genres.update(id, input.validated())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/genres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) throws SQLException {
        if (!genres.deleteUnused(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @GetMapping("/movies/{movieId}/genres")
    List<Long> assigned(@PathVariable long movieId) throws SQLException {
        return genres.assigned(movieId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/movies/{movieId}/genres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void attach(@PathVariable long movieId, @PathVariable long id) throws SQLException {
        if (!genres.attach(movieId, id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/movies/{movieId}/genres/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void detach(@PathVariable long movieId, @PathVariable long id) throws SQLException {
        if (!genres.detach(movieId, id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(SQLIntegrityConstraintViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> duplicate(SQLIntegrityConstraintViolationException ex) throws SQLException {
        if (ex.getErrorCode() != 1062) throw ex;
        return Map.of("message", "Bu tür adı zaten kullanılıyor.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> inUse(IllegalStateException error) {
        return Map.of("message", error.getMessage());
    }
}
