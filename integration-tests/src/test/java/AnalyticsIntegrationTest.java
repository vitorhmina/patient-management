import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

public class AnalyticsIntegrationTest {

    @Test
    public void shouldCountNewPatient() {
        String token = Gateway.token();
        int before = newPatients(token);

        Gateway.createPatient(token);

        int after = before;
        for (int attempt = 0; after == before && attempt < 15; attempt++) {
            Gateway.pause();
            after = newPatients(token);
        }
        assertTrue(after > before, "The new patient was not counted");
    }

    private static int newPatients(String token) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return Gateway.get("/api/analytics/new-patients?from=" + today.minusDays(1) + "&to=" + today.plusDays(1), token)
                .then().statusCode(200)
                .extract().jsonPath().getInt("newPatients.sum() ?: 0");
    }
}
