package io.github.corobo.shop.checkout.infrastructure.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.servlet.autoconfigure.MultipartAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.tomcat.autoconfigure.servlet.TomcatServletWebServerAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.DispatcherServletAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerRequest;
import org.springframework.web.servlet.function.ServerResponse;

/**
 * What a real server answers when it cannot read the parameters or the multipart body of a request.
 */
@SpringBootTest(classes = {ProblemDetailsHandler.class, UnreadableParametersTest.Echo.class},
        webEnvironment = WebEnvironment.RANDOM_PORT, properties = "server.tomcat.max-http-form-post-size=20B")
@ImportAutoConfiguration({JacksonAutoConfiguration.class, TomcatServletWebServerAutoConfiguration.class,
        MultipartAutoConfiguration.class, DispatcherServletAutoConfiguration.class, WebMvcAutoConfiguration.class,
        ErrorMvcAutoConfiguration.class})
class UnreadableParametersTest {

    @LocalServerPort
    int port;

    @Test
    void aQueryThatIsNotUtf8IsAProblem() throws Exception {
        var answer = send(request("/echo?text=%FF%FE"));

        assertThat(answer.statusCode()).isEqualTo(400);
        assertIsTheProblem(answer, "The parameters of the request cannot be read");
    }

    @Test
    void aFormThatIsTooLargeKeepsItsStatus() throws Exception {
        var answer = send(request("/echo").header("Content-Type", "application/x-www-form-urlencoded")
                .POST(BodyPublishers.ofString("text=more than twenty bytes")));

        assertThat(answer.statusCode()).isEqualTo(413);
        assertIsTheProblem(answer, "The parameters of the request cannot be read");
    }

    @Test
    void aBrokenFormOfAPutReachesTheOperation() throws Exception {
        var answer = send(request("/echo").header("Content-Type", "application/x-www-form-urlencoded")
                .PUT(BodyPublishers.ofString("text=%zz")));

        assertThat(answer.statusCode()).isEqualTo(200);
    }

    @Test
    void aMultipartWithoutABoundaryIsAProblem() throws Exception {
        assertIsAnUnreadableMultipart(send(multipart("multipart/form-data", "text")));
    }

    @Test
    void aMultipartThatIsCutIsAProblem() throws Exception {
        assertIsAnUnreadableMultipart(send(multipart("multipart/form-data; boundary=x",
                "--x\r\nContent-Disposition: form-data; name=\"text\"\r\n\r\ncut")));
    }

    @Test
    void aFileNameWithTheCharacterZeroIsAProblem() throws Exception {
        assertIsAnUnreadableMultipart(send(multipart("multipart/form-data; boundary=x",
                "--x\r\nContent-Disposition: form-data; name=\"f\"; filename=\"a\0b\"\r\n\r\ntext\r\n--x--\r\n")));
    }

    @Test
    void aMultipartThatTheServerCannotStoreIsNotTheFaultOfTheClient() {
        var failure = new MultipartException("Failed to parse", new IOException("No space left on device"));

        assertThatThrownBy(() -> new ProblemDetailsHandler().unreadableMultipart(failure)).isSameAs(failure);
    }

    private static void assertIsAnUnreadableMultipart(HttpResponse<String> answer) {
        assertThat(answer.statusCode()).isEqualTo(400);
        assertIsTheProblem(answer, "The multipart body of the request cannot be read");
    }

    private static void assertIsTheProblem(HttpResponse<String> answer, String detail) {
        assertThat(answer.headers().firstValue("Content-Type")).hasValue("application/problem+json");
        assertThat(answer.body()).contains("\"detail\":\"" + detail + "\"");
    }

    private HttpRequest.Builder multipart(String contentType, String body) {
        return request("/echo").header("Content-Type", contentType).POST(BodyPublishers.ofString(body));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private static HttpResponse<String> send(HttpRequest.Builder request) throws IOException, InterruptedException {
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    /** Reads one parameter. Without a stereotype, so that only this test has it. */
    static class Echo {

        @Bean
        RouterFunction<ServerResponse> echo() {
            return RouterFunctions.route().GET("/echo", Echo::text).POST("/echo", Echo::text)
                    .PUT("/echo", Echo::text).build();
        }

        private static ServerResponse text(ServerRequest request) {
            return ServerResponse.ok().body(request.param("text").orElse(""));
        }
    }
}
