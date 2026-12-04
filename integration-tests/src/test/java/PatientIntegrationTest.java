import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

public class PatientIntegrationTest {

    @Test
    public void shouldReturnPatientsWithValidToken() {
        Gateway.get("/api/patients", Gateway.token())
                .then()
                .statusCode(200)
                .body("patients", notNullValue());
    }

    @Test
    public void shouldReturn429AfterLimitExceeded() {
        String token = Gateway.token();
        int tooManyRequests = 0;

        for (int i = 0; i < 20; i++) {
            if (Gateway.withToken(token).get(Gateway.URL + "/api/patients").statusCode() == 429) {
                tooManyRequests++;
            }
        }

        assertTrue(tooManyRequests >= 1, "Expected at least 1 request to be rate limited (429)");
    }
}
