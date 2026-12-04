import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;

import io.restassured.RestAssured;
import io.restassured.response.Response;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

public class BillingIntegrationTest {

    @BeforeAll
    static void setUp() {
        RestAssured.baseURI = "http://localhost:4004";
    }

    @Test
    public void shouldOpenBillingAccountForNewPatient() throws InterruptedException {
        String token = given()
                .contentType("application/json")
                .body("{\"email\": \"testuser@test.com\", \"password\": \"password123\"}")
                .post("/auth/login")
                .then().statusCode(200)
                .extract().path("token");

        String patient = """
          {
            "name": "Billing Test",
            "email": "%s@test.com",
            "address": "1 Main Street",
            "dateOfBirth": "1995-09-09",
            "registeredDate": "2026-01-10"
          }
        """.formatted(UUID.randomUUID());
        String patientId = given()
                .header("Authorization", "Bearer " + token)
                .contentType("application/json")
                .body(patient)
                .post("/api/patients")
                .then().statusCode(200)
                .extract().path("id");

        // The account can arrive a little later, if the request went through Kafka
        Response account = null;
        for (int attempt = 0; attempt < 15; attempt++) {
            account = given()
                    .header("Authorization", "Bearer " + token)
                    .get("/api/billing-accounts/" + patientId);
            if (account.statusCode() == 200) {
                break;
            }
            Thread.sleep(1000);
        }
        assertEquals(200, account.statusCode());
        assertEquals(patientId, account.path("patientId"));
    }
}
