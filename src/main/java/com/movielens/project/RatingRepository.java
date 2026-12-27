// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class RatingRepository {
    private final Database database;

    RatingRepository(Database database) {
        this.database = database;
    }

    MovieRating find(long movieId, String viewer) throws SQLException {
        String sql = """
                SELECT r.score, r.review_text, r.contains_spoilers
                FROM users u CROSS JOIN movies m
                LEFT JOIN ratings r ON r.movie_id = m.movie_id AND r.user_id = u.user_id
                WHERE u.username = ? AND u.is_active AND m.movie_id = ?
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, viewer);
            statement.setLong(2, movieId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
                return new MovieRating(rows.getBigDecimal("score"), rows.getString("review_text"),
                        rows.getBoolean("contains_spoilers"));
            }
        }
    }

    void save(long movieId, String viewer, MovieRating rating) throws SQLException {
        String sql = """
                INSERT INTO ratings (user_id, movie_id, score, review_text, contains_spoilers)
                SELECT u.user_id, m.movie_id, ?, ?, ? FROM users u CROSS JOIN movies m
                WHERE u.username = ? AND u.is_active AND m.movie_id = ?
                ON DUPLICATE KEY UPDATE score = ?, review_text = ?, contains_spoilers = ?
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, rating.score());
            statement.setString(2, rating.review());
            statement.setBoolean(3, rating.spoilers());
            statement.setString(4, viewer);
            statement.setLong(5, movieId);
            statement.setBigDecimal(6, rating.score());
            statement.setString(7, rating.review());
            statement.setBoolean(8, rating.spoilers());
            if (statement.executeUpdate() == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
    }

    boolean delete(long movieId, String viewer) throws SQLException {
        String sql = """
                DELETE r FROM ratings r JOIN users u ON r.user_id = u.user_id
                WHERE u.username = ? AND u.is_active AND r.movie_id = ?
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, viewer);
            statement.setLong(2, movieId);
            return statement.executeUpdate() == 1;
        }
    }
}
