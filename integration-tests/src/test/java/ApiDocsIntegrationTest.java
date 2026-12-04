import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class ApiDocsIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"auth", "patients", "appointments"})
    public void shouldReturnApiDocs(String service) {
        Gateway.send(() -> given().get(Gateway.URL + "/api-docs/" + service))
                .then()
                .statusCode(200)
                .body("openapi", notNullValue());
    }
}
