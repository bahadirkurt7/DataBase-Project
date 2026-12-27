// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class GenreRepository {
    private final Database database;

    GenreRepository(Database database) {
        this.database = database;
    }

    record Genre(long id, String name, String description, int displayOrder, boolean active, long movieCount) {}

    List<Genre> all() throws SQLException {
        String sql = """
                SELECT g.genre_id, g.name, g.description, g.display_order, g.is_active, COUNT(mg.movie_id) AS movies
                FROM genres g LEFT JOIN movie_genres mg ON mg.genre_id = g.genre_id
                GROUP BY g.genre_id ORDER BY g.is_active DESC, g.display_order, g.name
                """;
        List<Genre> result = new ArrayList<>();
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql);
             var rows = statement.executeQuery()) {
            while (rows.next()) {
                result.add(new Genre(rows.getLong("genre_id"), rows.getString("name"),
                        rows.getString("description"), rows.getInt("display_order"),
                        rows.getBoolean("is_active"), rows.getLong("movies")));
            }
        }
        return result;
    }

    private void bind(PreparedStatement statement, GenreController.Input input) throws SQLException {
        statement.setString(1, input.name());
        statement.setString(2, input.description());
        statement.setInt(3, input.displayOrder());
        statement.setBoolean(4, input.active());
    }

    long create(GenreController.Input input) throws SQLException {
        String sql = "INSERT INTO genres (name, description, display_order, is_active) VALUES (?, ?, ?, ?)";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, input);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing genre ID");
                return keys.getLong(1);
            }
        }
    }

    boolean update(long id, GenreController.Input input) throws SQLException {
        String sql = "UPDATE genres SET name = ?, description = ?, display_order = ?, is_active = ? WHERE genre_id = ?";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            bind(statement, input);
            statement.setLong(5, id);
            return statement.executeUpdate() == 1;
        }
    }

    boolean deleteUnused(long id) throws SQLException {
        // Lock the parent so another connection cannot attach a movie between the check and DELETE.
        try (var connection = database.openConnection();
             var lock = connection.prepareStatement("SELECT genre_id FROM genres WHERE genre_id = ? FOR UPDATE");
             var used = connection.prepareStatement("SELECT 1 FROM movie_genres WHERE genre_id = ? LIMIT 1");
             var delete = connection.prepareStatement("DELETE FROM genres WHERE genre_id = ?")) {
            connection.setAutoCommit(false);
            try {
                lock.setLong(1, id);
                try (var rows = lock.executeQuery()) {
                    if (!rows.next()) {
                        connection.rollback();
                        return false;
                    }
                }
                used.setLong(1, id);
                try (var rows = used.executeQuery()) {
                    if (rows.next()) throw new IllegalStateException("Bu türe bağlı filmler var. Türü pasife alabilirsin.");
                }
                delete.setLong(1, id);
                delete.executeUpdate();
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    Optional<List<Long>> assigned(long movieId) throws SQLException {
        String sql = """
                SELECT mg.genre_id FROM movies m LEFT JOIN movie_genres mg ON mg.movie_id = m.movie_id
                WHERE m.movie_id = ? ORDER BY mg.genre_id
                """;
        List<Long> ids = new ArrayList<>();
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, movieId);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                do {
                    if (rows.getObject(1) != null) ids.add(rows.getLong(1));
                } while (rows.next());
            }
        }
        return Optional.of(ids);
    }

    boolean attach(long movieId, long genreId) throws SQLException {
        String sql = """
                INSERT INTO movie_genres (movie_id, genre_id)
                SELECT m.movie_id, g.genre_id FROM movies m CROSS JOIN genres g
                WHERE m.movie_id = ? AND g.genre_id = ? AND g.is_active
                ON DUPLICATE KEY UPDATE genre_id = movie_genres.genre_id
                """;
        return changeLink(sql, movieId, genreId);
    }

    boolean detach(long movieId, long genreId) throws SQLException {
        return changeLink("DELETE FROM movie_genres WHERE movie_id = ? AND genre_id = ?", movieId, genreId);
    }

    private boolean changeLink(String sql, long movieId, long genreId) throws SQLException {
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, movieId);
            statement.setLong(2, genreId);
            return statement.executeUpdate() > 0;
        }
    }
}
