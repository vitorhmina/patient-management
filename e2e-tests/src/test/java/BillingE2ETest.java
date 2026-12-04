import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

public class BillingE2ETest {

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

    @Test
    public void shouldCloseBillingAccountWhenPatientIsDeleted() {
        String token = Gateway.token();
        String patientId = Gateway.createPatient(token);
        Gateway.send(() -> Gateway.withToken(token).delete(Gateway.URL + "/api/patients/" + patientId))
                .then().statusCode(204);

        String path = "/api/billing-accounts/" + patientId;
        Response account = Gateway.get(path, token);
        for (int attempt = 0; account.path("closedAt") == null && attempt < 15; attempt++) {
            Gateway.pause();
            account = Gateway.get(path, token);
        }
        account.then().statusCode(200).body("closedAt", notNullValue());
    }
}
