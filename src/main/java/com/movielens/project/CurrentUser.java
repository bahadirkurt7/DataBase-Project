// Owner: Bahadır Kurt
package com.movielens.project;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;
import org.springframework.web.server.ResponseStatusException;

@Component
@RequestScope
class CurrentUser {
    static final List<String> DEMOS = List.of("bahadir_demo", "deniz_demo");
    private static final String KEY = "localAccount";
    private final HttpServletRequest request;
    private final UserRepository users;

    CurrentUser(HttpServletRequest request, UserRepository users) {
        this.request = request;
        this.users = users;
    }

    private record Identity(long id, String username) {}

    UserRepository.Credentials credentials() throws SQLException {
        var session = request.getSession();
        var identity = (Identity) session.getAttribute(KEY);
        String username = identity == null ? DEMOS.get(0) : identity.username();
        var record = users.find(username);
        // A deleted account's old session must not attach to a reused username.
        if (record.isEmpty() || (identity != null && identity.id() != record.get().profile().id())) {
            session.invalidate();
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Oturum sona erdi.");
        }
        return record.get();
    }

    String viewer() throws SQLException {
        String current = credentials().profile().username();
        String displayed = request.getHeader("X-Demo-User");
        if (displayed != null && !displayed.equals(current)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Hesap değişti.");
        }
        return current;
    }

    void select(UserRepository.Profile profile) {
        var session = request.getSession();
        request.changeSessionId();
        session.setAttribute(KEY, new Identity(profile.id(), profile.username()));
    }

    void logout() {
        request.getSession().invalidate();
    }
}
