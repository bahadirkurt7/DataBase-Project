// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class WatchlistRepository {
    private final Database database;
    WatchlistRepository(Database database) {
        this.database = database;
    }

    record Summary(long id, String title, String description, boolean isPublic, long movieCount, String owner) {}
    record Entry(long id, String title, Integer releaseYear) {}

    List<Summary> all(String username, boolean shared) throws SQLException {
        String scope = shared ? "w.is_public AND u.username <> ?" : "u.username = ?";
        String sql = """
                SELECT u.username, w.watchlist_id, w.title, w.description, w.is_public, COUNT(wm.movie_id) AS movie_count
                FROM watchlists w JOIN users u ON u.user_id = w.user_id
                LEFT JOIN watchlist_movies wm ON wm.watchlist_id = w.watchlist_id
                WHERE u.is_active AND %s
                GROUP BY w.watchlist_id, u.username
                ORDER BY w.created_at DESC, w.watchlist_id DESC
                """.formatted(scope);
        List<Summary> lists = new ArrayList<>();
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    lists.add(new Summary(rows.getLong("watchlist_id"), rows.getString("title"),
                            rows.getString("description"), rows.getBoolean("is_public"),
                            rows.getLong("movie_count"), rows.getString("username")));
                }
            }
        }
        return lists;
    }

    List<Entry> movies(long id, String username) throws SQLException {
        String sql = """
                SELECT m.movie_id, m.title, m.release_year
                FROM watchlists w JOIN users u ON u.user_id = w.user_id
                LEFT JOIN watchlist_movies wm ON wm.watchlist_id = w.watchlist_id
                LEFT JOIN movies m ON m.movie_id = wm.movie_id
                WHERE w.watchlist_id = ? AND (u.username = ? OR w.is_public) AND u.is_active
                ORDER BY wm.added_at DESC, wm.movie_id DESC
                """;
        List<Entry> entries = new ArrayList<>();
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setString(2, username);
            try (var rows = statement.executeQuery()) {
                if (!rows.next()) return null;
                // An empty list produces one row with NULL movie fields.
                do {
                    if (rows.getObject("movie_id") != null) {
                        entries.add(new Entry(rows.getLong("movie_id"), rows.getString("title"),
                                rows.getObject("release_year", Integer.class)));
                    }
                } while (rows.next());
            }
        }
        return entries;
    }

    long create(WatchlistInput input, String username) throws SQLException {
        String sql = """
                INSERT INTO watchlists (title, description, is_public, user_id)
                SELECT ?, ?, ?, user_id FROM users WHERE username = ? AND is_active
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, input.title());
            statement.setString(2, input.description());
            statement.setBoolean(3, input.isPublic());
            statement.setString(4, username);
            if (statement.executeUpdate() == 0) {
                throw new IllegalStateException("Örnek kullanıcı bulunamadı. Örnek verileri kontrol edin.");
            }
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing watchlist ID");
                return keys.getLong(1);
            }
        }
    }

    private static final String OWNER = " AND user_id = (SELECT user_id FROM users WHERE username = ? AND is_active)";

    boolean update(long id, WatchlistInput input, String username) throws SQLException {
        String sql = "UPDATE watchlists SET title = ?, description = ?, is_public = ? WHERE watchlist_id = ?" + OWNER;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, input.title());
            statement.setString(2, input.description());
            statement.setBoolean(3, input.isPublic());
            statement.setLong(4, id);
            statement.setString(5, username);
            return statement.executeUpdate() == 1;
        }
    }

    boolean delete(long id, String username) throws SQLException {
        String sql = "DELETE FROM watchlists WHERE watchlist_id = ?" + OWNER;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setString(2, username);
            return statement.executeUpdate() == 1;
        }
    }

    boolean addMovie(long id, long movieId, String username) throws SQLException {
        String sql = """
                INSERT INTO watchlist_movies (watchlist_id, movie_id)
                SELECT watchlist_id, ? FROM watchlists WHERE watchlist_id = ?
                """ + OWNER;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, movieId);
            statement.setLong(2, id);
            statement.setString(3, username);
            return statement.executeUpdate() == 1;
        }
    }

    boolean removeMovie(long id, long movieId, String username) throws SQLException {
        String sql = """
                DELETE wm FROM watchlist_movies wm JOIN watchlists w ON w.watchlist_id = wm.watchlist_id
                JOIN users u ON u.user_id = w.user_id
                WHERE w.watchlist_id = ? AND wm.movie_id = ? AND u.username = ? AND u.is_active
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            statement.setLong(2, movieId);
            statement.setString(3, username);
            return statement.executeUpdate() == 1;
        }
    }
}
