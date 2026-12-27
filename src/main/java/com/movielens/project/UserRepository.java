// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class UserRepository {
    private final Database database;

    UserRepository(Database database) {
        this.database = database;
    }

    record Profile(long id, String username, String displayName, String bio, boolean demo) {}
    record Credentials(Profile profile, String hash) {}

    Optional<Credentials> find(String username) throws SQLException {
        String sql = """
                SELECT user_id, username, display_name, bio, password_hash
                FROM users WHERE username = ? AND is_active AND movielens_id IS NULL
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (var row = statement.executeQuery()) {
                if (!row.next()) return Optional.empty();
                String hash = row.getString("password_hash");
                var profile = new Profile(row.getLong("user_id"), row.getString("username"),
                        row.getString("display_name"), row.getString("bio"), hash == null);
                return Optional.of(new Credentials(profile, hash));
            }
        }
    }

    Profile create(String username, String hash, String name, String bio) throws SQLException {
        String sql = "INSERT INTO users (username, password_hash, display_name, bio) VALUES (?, ?, ?, ?)";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, username);
            statement.setString(2, hash);
            statement.setString(3, name);
            statement.setString(4, bio);
            statement.executeUpdate();
            try (var keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("Missing user ID after insert");
                return new Profile(keys.getLong(1), username, name, bio, false);
            }
        }
    }

    boolean update(long id, String name, String bio) throws SQLException {
        String sql = """
                UPDATE users SET display_name = ?, bio = ?
                WHERE user_id = ? AND is_active AND movielens_id IS NULL AND password_hash IS NOT NULL
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, bio);
            statement.setLong(3, id);
            return statement.executeUpdate() == 1;
        }
    }

    boolean delete(long id) throws SQLException {
        String sql = """
                DELETE FROM users
                WHERE user_id = ? AND is_active AND movielens_id IS NULL AND password_hash IS NOT NULL
                """;
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }
}
