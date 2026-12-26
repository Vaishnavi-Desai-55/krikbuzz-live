package com.krikbuzz.live;

import static org.junit.jupiter.api.Assertions.*;

import com.krikbuzz.live.entity.Role;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.security.JwtService;
import com.krikbuzz.live.service.RateLimiter;
import com.krikbuzz.live.util.Cricket;
import java.time.Duration;
import org.springframework.test.util.ReflectionTestUtils;
import org.junit.jupiter.api.Test;

class UnitTest {
    @Test
    void scoreMaths() {
        assertEquals("4.3", Cricket.overs(27));
        assertEquals(8.0, Cricket.runRate(36, 27));
        assertEquals("6-10", Cricket.bucket(10));
    }

    @Test
    void predictionPoints() {
        assertEquals(10, Cricket.points("0-5", 5));
        assertEquals(3, Cricket.points("6-10", 11));
        assertEquals(0, Cricket.points("0-5", 11));
    }

    @Test
    void jwtRoundTripAndTamperedToken() {
        var jwt = new JwtService("unit-test-secret-unit-test-secret-1234", 1);
        var user = new User("A", "a@b.com", "x", Role.FAN);
        ReflectionTestUtils.setField(user, "id", 7L);
        String token = jwt.create(user);
        assertEquals(7L, jwt.parse(token).id());
        assertEquals("FAN", jwt.parse(token).role());
        assertThrows(RuntimeException.class, () -> jwt.parse(token + "x"));
    }

    @Test
    void sixthMessageInWindowIsRejected() {
        var limiter = new RateLimiter(null, null);
        for (int i = 0; i < 5; i++) limiter.check("u1", 5, Duration.ofSeconds(10));
        assertThrows(ApiException.class, () -> limiter.check("u1", 5, Duration.ofSeconds(10)));
    }
}
