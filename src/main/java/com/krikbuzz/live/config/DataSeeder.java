package com.krikbuzz.live.config;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.Role;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.util.Teams;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the demo match and the admin account. */
@Component
public class DataSeeder implements ApplicationRunner {
    private final MatchRepository matches;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public DataSeeder(MatchRepository matches, UserRepository users, PasswordEncoder encoder,
                      @Value("${app.admin.email}") String email, @Value("${app.admin.password}") String password) {
        this.matches = matches;
        this.users = users;
        this.encoder = encoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!matches.existsById("demo")) {
            matches.save(new Match("demo", Teams.A + " vs " + Teams.B, Teams.A, Teams.B));
        }
        if (!email.isBlank() && !password.isBlank() && !users.existsByEmail(email)) {
            users.save(new User("Admin", email, encoder.encode(password), Role.ADMIN));
        }
    }
}
