// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class TagController {
    private final TagRepository tags;
    private final CurrentUser current;

    TagController(TagRepository tags, CurrentUser current) {
        this.tags = tags;
        this.current = current;
    }

    record Input(String text, boolean isPublic) {
        Input validated() {
            String value = text == null ? "" : text.strip();
            if (value.isBlank() || value.codePointCount(0, value.length()) > 255) {
                throw new IllegalArgumentException("Etiket 1–255 karakter olmalı.");
            }
            return new Input(value, isPublic);
        }
    }

    @GetMapping("/tags")
    List<TagRepository.Tag> mine(@RequestParam(required = false) Long movieId) throws SQLException {
        return tags.forViewer(current.viewer(), movieId);
    }

    @PostMapping("/movies/{movieId}/tags")
    @ResponseStatus(HttpStatus.CREATED)
    Map<String, Long> create(@PathVariable long movieId, @RequestBody Input input) throws SQLException {
        long id = tags.create(current.viewer(), movieId, input.validated())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return Map.of("id", id);
    }

    @PutMapping("/tags/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @RequestBody Input input) throws SQLException {
        if (!tags.update(current.viewer(), id, input.validated())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/tags/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) throws SQLException {
        if (!tags.delete(current.viewer(), id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalid(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }
}
