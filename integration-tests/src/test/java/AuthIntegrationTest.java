import static org.hamcrest.Matchers.notNullValue;

import org.junit.jupiter.api.Test;

public class AuthIntegrationTest {

    @Test
    public void shouldReturnTokenOnValidLogin() {
        Gateway.login("testuser@test.com", "password123")
                .then()
                .statusCode(200)
                .body("token", notNullValue());
    }

    @Test
    public void shouldReturnUnauthorizedOnInvalidLogin() {
        Gateway.login("invalid_user@test.com", "wrongpassword")
                .then()
                .statusCode(401);
    }
}
