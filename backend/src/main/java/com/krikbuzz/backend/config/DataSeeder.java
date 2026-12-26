package com.krikbuzz.backend.config;

import com.krikbuzz.backend.model.Match;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.repository.MatchRepository;
import com.krikbuzz.backend.repository.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final MatchRepository matches;
    private final PasswordEncoder encoder;

    public DataSeeder(UserRepository users, MatchRepository matches, PasswordEncoder encoder) {
        this.users = users; this.matches = matches; this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (!users.existsByEmail("admin@krikbuzz.live")) {
            User admin = new User();
            admin.setEmail("admin@krikbuzz.live"); admin.setName("Admin"); admin.setRole("ADMIN");
            admin.setPasswordHash(encoder.encode("admin123")); users.save(admin);
        }
        if (!users.existsByEmail("fan@krikbuzz.live")) {
            User fan = new User();
            fan.setEmail("fan@krikbuzz.live"); fan.setName("Demo Fan"); fan.setRole("FAN");
            fan.setPasswordHash(encoder.encode("fan123")); users.save(fan);
        }
        if (!matches.existsById("demo")) {
            Match m = new Match();
            m.setId("demo"); m.setTitle("IND vs AUS — Demo T20"); m.setTeamA("IND"); m.setTeamB("AUS");
            matches.save(m);
        }
    }
}
