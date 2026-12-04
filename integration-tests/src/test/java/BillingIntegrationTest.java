import static org.hamcrest.Matchers.equalTo;

import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

public class BillingIntegrationTest {

    @Test
    public void shouldOpenBillingAccountForNewPatient() {
        String token = Gateway.token();
        String patientId = Gateway.createPatient(token);

        // The account can arrive a little later, if the request went through Kafka
        Response account = Gateway.get("/api/billing-accounts/" + patientId, token);
        for (int attempt = 0; account.statusCode() == 404 && attempt < 15; attempt++) {
            Gateway.pause();
            account = Gateway.get("/api/billing-accounts/" + patientId, token);
        }
        account.then().statusCode(200).body("patientId", equalTo(patientId));
    }
}
