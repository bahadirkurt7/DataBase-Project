// Owner: TODO (team member responsible for this file)
package com.movielens.project;

import java.sql.SQLException;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MovieController {
    private final MovieRepository movies;

    MovieController(MovieRepository movies) {
        this.movies = movies;
    }

    @GetMapping("/api/movies")
    List<MovieRepository.Movie> listMovies() throws SQLException {
        return movies.listMovies();
    }
}
