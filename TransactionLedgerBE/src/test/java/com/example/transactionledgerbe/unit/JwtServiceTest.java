package com.example.transactionledgerbe.unit;


import com.example.transactionledgerbe.config.JwtProperties;
import com.example.transactionledgerbe.model.User;
import com.example.transactionledgerbe.security.AuthenticatedUser;
import com.example.transactionledgerbe.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-0123456789abcdef0123456789";
    private static final UUID USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String EMAIL = "abd@example.com";

    private User user;

    @BeforeEach
    void setUp() {
        user = BeanUtils.instantiateClass(User.class);        
        ReflectionTestUtils.setField(user, "id", USER_ID);
        ReflectionTestUtils.setField(user, "email", EMAIL);
    }

    @Test
    void generatedTokenRoundTripsToTheSameUser() {
        JwtService jwt = new JwtService(new JwtProperties(SECRET, 30));

        var parsed = jwt.parse(jwt.generate(user));

        assertThat(parsed).contains(new AuthenticatedUser(USER_ID, EMAIL));
    }

    @Test
    void reportsTheConfiguredLifetimeInSeconds() {
        assertThat(new JwtService(new JwtProperties(SECRET, 30)).expiresInSeconds()).isEqualTo(1800);
    }

    @Test
    void rejectsAnExpiredToken() {
        JwtService expired = new JwtService(new JwtProperties(SECRET, -1));  

        assertThat(expired.parse(expired.generate(user))).isEmpty();
    }

    @Test
    void rejectsATokenWhosePayloadWasTampered() {
        JwtService jwt = new JwtService(new JwtProperties(SECRET, 30));
        String[] parts = jwt.generate(user).split("\\.");
        char original = parts[1].charAt(10);
        String tamperedPayload = parts[1].substring(0, 10) + (original == 'A' ? 'B' : 'A') + parts[1].substring(11);

        assertThat(jwt.parse(parts[0] + "." + tamperedPayload + "." + parts[2])).isEmpty();
    }

    @Test
    void rejectsATokenSignedWithAnotherSecret() {
        JwtService issuer = new JwtService(new JwtProperties("another-secret-0123456789abcdef0123456789", 30));
        JwtService verifier = new JwtService(new JwtProperties(SECRET, 30));

        assertThat(verifier.parse(issuer.generate(user))).isEmpty();
    }

    @Test
    void rejectsAnUnsignedAlgNoneToken() {
        String unsigned = Jwts.builder().subject(USER_ID.toString()).claim("email", EMAIL).compact();

        assertThat(new JwtService(new JwtProperties(SECRET, 30)).parse(unsigned)).isEmpty();
    }

    @Test
    void rejectsGarbageWithoutThrowing() {
        JwtService jwt = new JwtService(new JwtProperties(SECRET, 30));

        assertThat(jwt.parse("not-a-jwt")).isEmpty();
        assertThat(jwt.parse("")).isEmpty();
        assertThat(jwt.parse("a.b.c")).isEmpty();
    }

    @Test
    void refusesToStartWithAWeakSecret() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties("too-short", 30)))
                .isInstanceOf(WeakKeyException.class);
    }
}
