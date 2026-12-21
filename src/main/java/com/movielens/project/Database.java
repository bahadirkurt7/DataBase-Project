// Owner: TODO (team member responsible for this file)
package com.movielens.project;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
class Database {
    private final String url;
    private final String username;
    private final String password;

    Database(
            @Value("${movielens.database.url}") String url,
            @Value("${movielens.database.username}") String username,
            @Value("${movielens.database.password}") String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }
}
