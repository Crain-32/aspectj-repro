package demo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;

/** The user only has ROLE_USER, so both endpoints should answer 403. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class AspectJModeTests {

    @Value("${local.server.port}")
    int port;

    @Test
    void methodLevelRuleIsEnforced() throws Exception {
        assertThat(status("/method/pre-authorize")).isEqualTo(403);
    }

    @Test
    void classLevelRuleIsEnforced() throws Exception {
        assertThat(status("/class/pre-authorize")).isEqualTo(403);
    }

    int status(String path) throws Exception {
        String credentials = Base64.getEncoder().encodeToString("user:password".getBytes());
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Authorization", "Basic " + credentials)
            .build();
        return HttpClient.newHttpClient().send(request, BodyHandlers.ofString()).statusCode();
    }
}
