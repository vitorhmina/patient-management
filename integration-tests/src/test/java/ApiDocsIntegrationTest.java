import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import io.restassured.response.Response;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public class ApiDocsIntegrationTest {

    @ParameterizedTest
    @ValueSource(strings = {"auth", "patients", "appointments"})
    public void shouldReturnApiDocs(String service) throws InterruptedException {
        Response response = given().get("http://localhost:4004/api-docs/" + service);
        for (int attempt = 0; response.statusCode() == 429 && attempt < 5; attempt++) {
            Thread.sleep(1000); // other tests use up the rate limit
            response = given().get("http://localhost:4004/api-docs/" + service);
        }

        assertEquals(200, response.statusCode());
        assertNotNull(response.path("openapi"));
    }
}
