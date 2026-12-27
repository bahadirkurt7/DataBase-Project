// Owner: Bahadır Kurt
package com.movielens.project;

import java.sql.SQLException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/demo-user")
class DemoUserController {
    private final UserRepository users;
    private final CurrentUser current;

    DemoUserController(UserRepository users, CurrentUser current) {
        this.users = users;
        this.current = current;
    }

    record Selection(String username) {}
    record State(String username, List<String> accounts) {}

    @GetMapping
    State state() throws SQLException {
        return new State(current.credentials().profile().username(), CurrentUser.DEMOS);
    }

    @PutMapping
    State select(@RequestBody Selection selection) throws SQLException {
        String name = selection.username();
        if (name == null || !CurrentUser.DEMOS.contains(name)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
        var profile = users.find(name).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)).profile();
        if (!profile.demo()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        current.select(profile);
        return new State(name, CurrentUser.DEMOS);
    }
}
