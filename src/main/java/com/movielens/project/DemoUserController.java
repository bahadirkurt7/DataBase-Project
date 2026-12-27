// Owner: Bahadır Kurt
package com.movielens.project;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/demo-user")
class DemoUserController {
    private static final List<String> ACCOUNTS = List.of("bahadir_demo", "deniz_demo");
    private static final String KEY = "demoUsername";
    private final Database database;

    DemoUserController(Database database) {
        this.database = database;
    }

    record Selection(String username) {}
    record State(String username, List<String> accounts) {}

    static String current(HttpSession session) {
        String selected = (String) session.getAttribute(KEY);
        return selected == null ? ACCOUNTS.get(0) : selected;
    }

    static String viewer(HttpServletRequest request) {
        String current = current(request.getSession());
        String displayed = request.getHeader("X-Demo-User");
        if (displayed != null && !displayed.equals(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Örnek hesap değişti.");
        }
        return current;
    }

    @GetMapping
    State state(HttpSession session) {
        return new State(current(session), ACCOUNTS);
    }

    @PutMapping
    State select(@RequestBody Selection selection, HttpSession session) throws SQLException {
        String username = selection.username();
        if (username == null || !ACCOUNTS.contains(username)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        String sql = "SELECT user_id FROM users WHERE username = ? AND is_active";
        try (var connection = database.openConnection();
             var statement = connection.prepareStatement(sql)) {
            statement.setString(1, username);
            try (var row = statement.executeQuery()) {
                if (!row.next()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
            }
        }
        session.setAttribute(KEY, username);
        return state(session);
    }
}
