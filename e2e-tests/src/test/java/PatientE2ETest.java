import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

public class PatientE2ETest {

    @Test
    public void shouldReturnPatientsWithValidToken() {
        Gateway.get("/api/patients", Gateway.token())
                .then()
                .statusCode(200)
                .body("patients", notNullValue());
    }

    @Test
    public void shouldCreateUpdateAndDeletePatient() {
        String token = Gateway.token();
        String path = "/api/patients/" + Gateway.createPatient(token);
        String renamed = Gateway.patient("Renamed Patient", UUID.randomUUID() + "@test.com");

        Gateway.send(() -> Gateway.withJson(token, renamed).put(Gateway.URL + path)).then().statusCode(200);
        Gateway.get(path, token).then().statusCode(200).body("name", equalTo("Renamed Patient"));

        Gateway.send(() -> Gateway.withToken(token).delete(Gateway.URL + path)).then().statusCode(204);
        Gateway.get(path, token).then().statusCode(404);
    }

    @Test
    public void shouldOnlyLetAdminsDeletePatients() {
        String path = "/api/patients/" + Gateway.createPatient(Gateway.token());
        String receptionist = Gateway.login("receptionist@test.com", "password123").path("accessToken");

        Gateway.get(path, receptionist).then().statusCode(200);
        Gateway.send(() -> Gateway.withToken(receptionist).delete(Gateway.URL + path)).then().statusCode(403);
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
