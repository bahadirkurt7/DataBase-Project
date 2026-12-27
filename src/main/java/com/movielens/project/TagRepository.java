// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.OptionalLong;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class TagRepository {
    private final Database database;

    TagRepository(Database database) {
        this.database = database;
    }

    record Tag(long id, long movieId, String title, Integer year, String text, boolean isPublic, String status) {}

    List<Tag> forViewer(String viewer, Long movieId) throws SQLException {
        String sql = """
                SELECT t.tag_id, m.movie_id, m.title, m.release_year, t.tag_text, t.is_public, t.moderation_status
                FROM tags t JOIN users u ON u.user_id = t.user_id JOIN movies m ON m.movie_id = t.movie_id
                WHERE u.username = ? AND u.is_active AND (? IS NULL OR t.movie_id = ?)
                ORDER BY t.updated_at DESC, t.tag_id DESC
                """;
        List<Tag> result = new ArrayList<>();
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, viewer);
            statement.setObject(2, movieId);
            statement.setObject(3, movieId);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new Tag(rows.getLong("tag_id"), rows.getLong("movie_id"), rows.getString("title"),
                            rows.getObject("release_year", Integer.class), rows.getString("tag_text"),
                            rows.getBoolean("is_public"), rows.getString("moderation_status")));
                }
            }
        }
        return result;
    }

    OptionalLong create(String viewer, long movieId, TagController.Input input) throws SQLException {
        String sql = """
                INSERT INTO tags (user_id, movie_id, tag_text, is_public)
                SELECT u.user_id, m.movie_id, ?, ? FROM users u CROSS JOIN movies m
                WHERE u.username = ? AND u.is_active AND m.movie_id = ?
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, input.text());
            statement.setBoolean(2, input.isPublic());
            statement.setString(3, viewer);
            statement.setLong(4, movieId);
            if (statement.executeUpdate() == 0) return OptionalLong.empty();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing tag ID");
                return OptionalLong.of(keys.getLong(1));
            }
        }
    }

    boolean update(String viewer, long id, TagController.Input input) throws SQLException {
        // Changing an approved label requires a new review. Hidden labels stay hidden.
        String sql = """
                UPDATE tags t JOIN users u ON u.user_id = t.user_id
                SET t.moderation_status = IF(t.moderation_status = 'approved'
                    AND BINARY t.tag_text <> BINARY ?, 'pending', t.moderation_status),
                    t.tag_text = ?, t.is_public = ?
                WHERE t.tag_id = ? AND u.username = ? AND u.is_active
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, input.text());
            statement.setString(2, input.text());
            statement.setBoolean(3, input.isPublic());
            statement.setLong(4, id);
            statement.setString(5, viewer);
            return statement.executeUpdate() == 1;
        }
    }

    boolean delete(String viewer, long id) throws SQLException {
        String sql = """
                DELETE t FROM tags t JOIN users u ON u.user_id = t.user_id
                WHERE t.tag_id = ? AND u.username = ? AND u.is_active
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setString(2, viewer);
            return statement.executeUpdate() == 1;
        }
    }
}
