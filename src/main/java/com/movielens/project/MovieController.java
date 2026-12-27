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
@RequestMapping("/api/movies")
class MovieController {
    private final MovieRepository movies;

    MovieController(MovieRepository movies) {
        this.movies = movies;
    }

    @GetMapping
    List<MovieRepository.Movie> listMovies(@RequestParam(defaultValue = "") String q,
                                            @RequestParam(required = false) Integer year,
                                            @RequestParam(defaultValue = "") String genre) throws SQLException {
        return movies.listMovies(q.strip(), year, genre.strip(), 1).items();
    }

    @GetMapping(params = "page")
    MovieRepository.MoviePage page(@RequestParam(defaultValue = "") String q,
                                   @RequestParam(required = false) Integer year,
                                   @RequestParam(defaultValue = "") String genre,
                                   @RequestParam long page) throws SQLException {
        if (page < 1) throw new IllegalArgumentException("Sayfa numarası pozitif olmalı.");
        return movies.listMovies(q.strip(), year, genre.strip(), page);
    }

    @GetMapping("/genres")
    List<String> genres() throws SQLException {
        return movies.activeGenres();
    }

    @GetMapping("/{id}/community")
    MovieRepository.Community community(@PathVariable long id) throws SQLException {
        return movies.community(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @GetMapping("/{id}")
    MovieRepository.Movie detail(@PathVariable long id) throws SQLException {
        return movies.find(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PostMapping
    ResponseEntity<MovieRepository.Movie> create(@RequestBody MovieInput input) throws SQLException {
        long id = movies.create(input.validated());
        return ResponseEntity.created(URI.create("/api/movies/" + id)).body(detail(id));
    }

    @PutMapping("/{id}")
    MovieRepository.Movie update(@PathVariable long id, @RequestBody MovieInput input) throws SQLException {
        if (!movies.update(id, input.validated())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return detail(id);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<?> delete(@PathVariable long id) throws SQLException {
        try {
            return movies.delete(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
        } catch (SQLIntegrityConstraintViolationException ex) {
            if (ex.getErrorCode() != 1451) {
                throw ex;
            }
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message",
                    "Önce filme bağlı puanları, etiketleri ve izleme listesi kayıtlarını kaldırın."));
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalidMovie(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }
}
