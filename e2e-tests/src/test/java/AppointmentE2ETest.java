import static org.hamcrest.Matchers.equalTo;

import io.restassured.response.Response;
import org.junit.jupiter.api.Test;

public class AppointmentE2ETest {

    @Test
    public void shouldBookAndCancelAppointmentForNewPatient() {
        String token = Gateway.token();
        String appointment = """
          {
            "patientId": "%s",
            "startTime": "2099-05-20T10:00:00",
            "endTime": "2099-05-20T10:30:00",
            "reason": "Check-up"
          }
        """.formatted(Gateway.createPatient(token));

        // The appointment service hears about new patients through Kafka, a moment later
        Response booked = book(token, appointment);
        for (int attempt = 0; booked.statusCode() == 400 && attempt < 15; attempt++) {
            Gateway.pause();
            booked = book(token, appointment);
        }
        booked.then().statusCode(201).body("patientName", equalTo("Test Patient"));

        String path = "/api/appointments/" + booked.path("id");
        Gateway.send(() -> Gateway.withToken(token).delete(Gateway.URL + path)).then().statusCode(204);
    }

    private static Response book(String token, String appointment) {
        return Gateway.send(() -> Gateway.withJson(token, appointment).post(Gateway.URL + "/api/appointments"));
    }
}
