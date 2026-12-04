import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.restassured.response.Response;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

public class AnalyticsIntegrationTest {

    private static final String GATEWAY = "http://localhost:4004";

    @Test
    public void shouldCountNewPatient() throws InterruptedException {
        String token = "Bearer " + send(() -> given()
                .contentType("application/json")
                .body("{\"email\": \"testuser@test.com\", \"password\": \"password123\"}")
                .post(GATEWAY + "/auth/login")).<String>path("token");
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        String report = GATEWAY + "/api/analytics/new-patients?from=" + today + "&to=" + today.plusDays(1);
        int before = total(send(() -> given().header("Authorization", token).get(report)));

        send(() -> given()
                .header("Authorization", token)
                .contentType("application/json")
                .body("""
                  {
                    "name": "Analytics Test",
                    "email": "%s@test.com",
                    "address": "1 Main Street",
                    "dateOfBirth": "1995-09-09",
                    "registeredDate": "2026-01-10"
                  }
                """.formatted(UUID.randomUUID()))
                .post(GATEWAY + "/api/patients"));

        int after = before;
        for (int attempt = 0; attempt < 15 && after == before; attempt++) {
            Thread.sleep(1000);
            after = total(send(() -> given().header("Authorization", token).get(report)));
        }
        assertTrue(after > before, "The new patient was not counted");
    }

    private static int total(Response report) {
        return report.jsonPath().getInt("newPatients.sum() ?: 0");
    }

    /** Waits and tries again when other tests have used up the rate limit. */
    private static Response send(Supplier<Response> request) throws InterruptedException {
        Response response = request.get();
        for (int attempt = 0; response.statusCode() == 429 && attempt < 5; attempt++) {
            Thread.sleep(1000);
            response = request.get();
        }
        return response.then().statusCode(200).extract().response();
    }
}
