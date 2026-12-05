import static io.restassured.RestAssured.given;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import java.util.UUID;
import java.util.function.Supplier;

/** Calls the running system through the API gateway. */
final class Gateway {

    static final String URL = "http://localhost:4004";

    private Gateway() {
    }

    /** Waits and tries again when other tests have used up the rate limit. */
    static Response send(Supplier<Response> request) {
        Response response = request.get();
        for (int attempt = 0; response.statusCode() == 429 && attempt < 10; attempt++) {
            pause();
            response = request.get();
        }
        return response;
    }

    static Response login(String email, String password) {
        return send(() -> given()
                .contentType("application/json")
                .body("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password))
                .post(URL + "/auth/login"));
    }

    static String token() {
        return login("testuser@test.com", "password123").then().statusCode(200).extract().path("accessToken");
    }

    static RequestSpecification withToken(String token) {
        return given().header("Authorization", "Bearer " + token);
    }

    static Response get(String path, String token) {
        return send(() -> withToken(token).get(URL + path));
    }

    /** Creates a patient with a new email address and returns the patient's id. */
    static String createPatient(String token) {
        String patient = patient("Test Patient", UUID.randomUUID() + "@test.com");
        return send(() -> withJson(token, patient).post(URL + "/api/patients"))
                .then().statusCode(201).extract().path("id");
    }

    static String patient(String name, String email) {
        return """
          {
            "name": "%s",
            "email": "%s",
            "address": "1 Main Street",
            "dateOfBirth": "1995-09-09",
            "registeredDate": "2026-01-10"
          }
        """.formatted(name, email);
    }

    static RequestSpecification withJson(String token, String body) {
        return withToken(token).contentType("application/json").body(body);
    }

    static void pause() {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
