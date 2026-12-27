// Owner: Bahadır Kurt
package com.movielens.project;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/movies/{movieId}/rating")
class RatingController {
    private final RatingRepository ratings;

    RatingController(RatingRepository ratings) {
        this.ratings = ratings;
    }

    @GetMapping
    MovieRating get(@PathVariable long movieId, HttpServletRequest request) throws SQLException {
        return ratings.find(movieId, DemoUserController.viewer(request));
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void save(@PathVariable long movieId, @RequestBody MovieRating input, HttpServletRequest request) throws SQLException {
        ratings.save(movieId, DemoUserController.viewer(request), input.validated());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long movieId, HttpServletRequest request) throws SQLException {
        if (!ratings.delete(movieId, DemoUserController.viewer(request))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, String> invalidRating(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }
}
