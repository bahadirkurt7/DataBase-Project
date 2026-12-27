// Owner: Bahadır Kurt
package com.movielens.project;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/watchlists")
class WatchlistController {
    private final WatchlistRepository lists;
    private final HttpServletRequest request;

    WatchlistController(WatchlistRepository lists, HttpServletRequest request) {
        this.request = request;
        this.lists = lists;
    }

    private String viewer() {
        String current = DemoUserController.current(request.getSession());
        String displayed = request.getHeader("X-Demo-User");
        if (displayed != null && !displayed.equals(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Örnek hesap değişti.");
        }
        return current;
    }

    @GetMapping
    List<WatchlistRepository.Summary> all(@RequestParam(defaultValue = "false") boolean shared) throws SQLException {
        return lists.all(viewer(), shared);
    }

    @GetMapping("/{id}/movies")
    List<WatchlistRepository.Entry> movies(@PathVariable long id) throws SQLException {
        var entries = lists.movies(id, viewer());
        if (entries == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return entries;
    }

    @PostMapping
    ResponseEntity<Map<String, Long>> create(@RequestBody WatchlistInput input) throws SQLException {
        long id = lists.create(input.validated(), viewer());
        return ResponseEntity.created(URI.create("/api/watchlists/" + id + "/movies")).body(Map.of("id", id));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @RequestBody WatchlistInput input) throws SQLException {
        if (!lists.update(id, input.validated(), viewer())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) throws SQLException {
        if (!lists.delete(id, viewer())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @PostMapping("/{id}/movies/{movieId}")
    ResponseEntity<?> add(@PathVariable long id, @PathVariable long movieId) throws SQLException {
        try {
            return lists.addMovie(id, movieId, viewer()) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
        } catch (SQLIntegrityConstraintViolationException error) {
            return switch (error.getErrorCode()) {
                case 1062 -> ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Film zaten bu listede."));
                case 1452 -> ResponseEntity.notFound().build();
                default -> throw error;
            };
        }
    }

    @DeleteMapping("/{id}/movies/{movieId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable long id, @PathVariable long movieId) throws SQLException {
        if (!lists.removeMovie(id, movieId, viewer())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalidInput(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    Map<String, String> missingUser(IllegalStateException error) {
        return Map.of("message", error.getMessage());
    }
}
