package jamuz.soulseek;

import com.google.gson.JsonParser;
import jamuz.Options;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SlskdClientTest {
    @Test
    void shouldExposeServerExceptionType() {
        SlskdClient.ServerException ex = new SlskdClient.ServerException("err");
        assertEquals("err", ex.getMessage());
    }

    @Test
    void externalClientUsesConfiguredUrlAndWebCredentials(@TempDir Path temp) throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"token\":\"test-token\"}"));
            server.enqueue(new MockResponse().setBody("{}"));
            server.start();
            Path file = Files.createFile(temp.resolve("Slsk.properties"));
            Options options = new Options(file.toString());
            options.set("slsk.external", "true");
            options.set("slsk.external.url", server.url("/proxy/").toString());
            options.set("slsk.external.username", "web-user");
            options.set("slsk.external.password", "web-password");
            SlskdClient client = SlskdClient.fromOptions(options);
            client.checkToken();
            RecordedRequest login = server.takeRequest();
            assertEquals("/proxy/api/v0/session", login.getPath());
            var credentials = JsonParser.parseString(login.getBody().readUtf8()).getAsJsonObject();
            assertEquals("web-user", credentials.get("username").getAsString());
            assertEquals("web-password", credentials.get("password").getAsString());
            RecordedRequest request = server.takeRequest();
            assertEquals("/proxy/api/v0/server", request.getPath());
            assertEquals("Bearer test-token", request.getHeader("Authorization"));
        }
    }

    @Test
    void externalClientRejectsBadUrlAndFailedAuthentication() throws Exception {
        assertThrows(IOException.class, () -> new SlskdClient("http://user:pass@localhost/", "a", "b"));
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(401));
            server.start();
            assertThrows(SlskdClient.ServerException.class,
                    () -> new SlskdClient(server.url("/").toString(), "wrong", "wrong"));
        }
    }

    @Test
    void externalModeIsOffByDefault(@TempDir Path temp) throws IOException {
        Options options = new Options(Files.createFile(temp.resolve("Slsk.properties")).toString());
        assertFalse(SlskdClient.isExternal(options));
        assertEquals(SlskdClient.DEFAULT_URL, SlskdClient.serverUrl(options));
    }
}
