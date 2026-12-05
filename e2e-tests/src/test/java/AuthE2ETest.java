import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;

public class AuthE2ETest {

    @Test
    public void shouldReturnTokensOnValidLogin() {
        Gateway.login("testuser@test.com", "password123")
                .then()
                .statusCode(200)
                .body("accessToken", notNullValue())
                .body("refreshToken", notNullValue());
    }

    @Test
    public void shouldReturnUnauthorizedOnInvalidLogin() {
        Gateway.login("invalid_user@test.com", "wrongpassword")
                .then()
                .statusCode(401);
    }

    @Test
    public void refreshTokenWorksOnceAndReusingItEndsTheLogin() {
        Response login = Gateway.login("testuser@test.com", "password123");
        Response refreshed = refresh(login.path("refreshToken"));
        refreshed.then().statusCode(200);
        Gateway.get("/api/patients", refreshed.path("accessToken")).then().statusCode(200);

        refresh(login.path("refreshToken")).then().statusCode(401);

        Gateway.get("/api/patients", refreshed.path("accessToken")).then().statusCode(401);
    }

    @Test
    public void logoutStopsTheAccessTokenAtOnce() {
        Response login = Gateway.login("testuser@test.com", "password123");
        String accessToken = login.path("accessToken");
        Gateway.get("/api/patients", accessToken).then().statusCode(200);

        Gateway.send(() -> withRefreshToken(login.path("refreshToken")).post(Gateway.URL + "/auth/logout"))
                .then().statusCode(204);

        Gateway.get("/api/patients", accessToken).then().statusCode(401);
    }

    private static Response refresh(String refreshToken) {
        return Gateway.send(() -> withRefreshToken(refreshToken).post(Gateway.URL + "/auth/refresh"));
    }

    private static RequestSpecification withRefreshToken(String refreshToken) {
        return given().contentType("application/json").body("{\"refreshToken\": \"%s\"}".formatted(refreshToken));
    }
}
