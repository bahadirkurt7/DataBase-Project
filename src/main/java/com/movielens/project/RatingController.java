// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/movies/{movieId}/rating")
class RatingController {
    private final RatingRepository ratings;
    private final CurrentUser current;

    RatingController(RatingRepository ratings, CurrentUser current) {
        this.current = current;
        this.ratings = ratings;
    }

    @GetMapping
    MovieRating get(@PathVariable long movieId) throws SQLException {
        return ratings.find(movieId, current.viewer());
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable long movieId, @RequestBody MovieRating input) throws SQLException {
        ratings.save(movieId, current.viewer(), input.validated());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long movieId) throws SQLException {
        if (!ratings.delete(movieId, current.viewer())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalidRating(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }
}
