import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

public class TracingE2ETest {

    /** One trace covers the gateway, the patient service, the outbox, Kafka and the appointment service. */
    @Test
    public void shouldFollowNewPatientThroughKafka() {
        Gateway.createPatient(Gateway.token());

        List<?> traces = List.of();
        for (int attempt = 0; traces.isEmpty() && attempt < 60; attempt++) {
            Gateway.pause();
            traces = given()
                    .queryParam("q", "{resource.service.name=\"api-gateway\"} && {resource.service.name=\"appointment-service\" && kind=consumer}")
                    .get("http://localhost:3200/api/search")
                    .then().statusCode(200)
                    .extract().path("traces");
        }
        assertFalse(traces.isEmpty(), "No trace goes from the gateway to the appointment service");
    }
}
