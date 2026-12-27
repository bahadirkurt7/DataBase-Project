// Owner: Bahadır Kurt
package com.movielens.project;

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
    private final CurrentUser current;

    WatchlistController(WatchlistRepository lists, CurrentUser current) {
        this.current = current;
        this.lists = lists;
    }

    @GetMapping
    List<WatchlistRepository.Summary> all(@RequestParam(defaultValue = "false") boolean shared) throws SQLException {
        return lists.all(current.viewer(), shared);
    }

    @GetMapping("/{id}/movies")
    List<WatchlistRepository.Entry> movies(@PathVariable long id) throws SQLException {
        var entries = lists.movies(id, current.viewer());
        if (entries == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return entries;
    }

    @PostMapping
    ResponseEntity<Map<String, Long>> create(@RequestBody WatchlistInput input) throws SQLException {
        long id = lists.create(input.validated(), current.viewer());
        return ResponseEntity.created(URI.create("/api/watchlists/" + id + "/movies")).body(Map.of("id", id));
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@PathVariable long id, @RequestBody WatchlistInput input) throws SQLException {
        if (!lists.update(id, input.validated(), current.viewer())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) throws SQLException {
        if (!lists.delete(id, current.viewer())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @PostMapping("/{id}/movies/{movieId}")
    ResponseEntity<?> add(@PathVariable long id, @PathVariable long movieId) throws SQLException {
        try {
            return lists.addMovie(id, movieId, current.viewer()) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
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
        if (!lists.removeMovie(id, movieId, current.viewer())) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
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
