// Owner: TODO (team member responsible for this file)
package com.movielens.project;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class MovieRepository {
    private final Database database;

    MovieRepository(Database database) {
        this.database = database;
    }

    List<Movie> listMovies() throws SQLException {
        String sql = """
                SELECT movie_id, title, release_year
                FROM movies
                ORDER BY title, movie_id
                LIMIT 100
                """;

        List<Movie> movies = new ArrayList<>();
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql);
             var rows = statement.executeQuery()) {
            while (rows.next()) {
                movies.add(new Movie(
                        rows.getLong("movie_id"),
                        rows.getString("title"),
                        rows.getObject("release_year", Integer.class)));
            }
        }
        return movies;
    }

    record Movie(long id, String title, Integer releaseYear) {}
}
