package jamuz.soulseek;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import jamuz.Options;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SlskdClientTest {
    @Test
    void networkConnectionIsDetectedConnectedAndDisconnected() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"token\":\"t\"}"));
            server.enqueue(new MockResponse().setBody("{\"isLoggedIn\":false}"));
            server.enqueue(new MockResponse().setBody("{\"isLoggedIn\":false}"));
            server.enqueue(new MockResponse().setResponseCode(204));
            server.enqueue(new MockResponse().setBody("{\"isLoggedIn\":true}"));
            server.enqueue(new MockResponse().setResponseCode(204));
            server.start();
            Slsk slsk = new Slsk(new SlskdClient(server.url("/").toString(), "web", "password"), List.of());
            assertFalse(slsk.isNetworkConnected());
            assertTrue(slsk.connectNetwork(java.time.Duration.ofSeconds(5)));
            assertTrue(slsk.disconnectNetwork());
            server.takeRequest();
            server.takeRequest();
            server.takeRequest();
            assertEquals("PUT", server.takeRequest().getMethod());
            server.takeRequest();
            assertEquals("DELETE", server.takeRequest().getMethod());
        }
    }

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

    @Test
    void completedSearchHandlesResponsesAndLargeFiles() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("{\"token\":\"test-token\"}"));
            server.enqueue(new MockResponse().setBody("{\"id\":\"search-id\",\"isComplete\":false}"));
            server.enqueue(new MockResponse().setBody("{\"id\":\"search-id\",\"isComplete\":true,"
                    + "\"state\":\"Completed, TimedOut\",\"fileCount\":2,\"responseCount\":1}"));
            server.enqueue(new MockResponse().setBody("[{\"username\":\"peer\",\"queueLength\":3000000000,"
                    + "\"files\":[{\"filename\":\"Album\\\\large.flac\",\"size\":3000000000},"
                    + "{\"filename\":\"Album\\\\cover.jpg\",\"size\":100}]}]"));
            server.enqueue(new MockResponse().setResponseCode(204));
            server.enqueue(new MockResponse().setResponseCode(200));
            server.enqueue(new MockResponse().setBody("{\"username\":\"peer\",\"directories\":[{\"files\":["
                    + "{\"filename\":\"Album\\\\large.flac\",\"size\":3000000000,"
                    + "\"startOffset\":2500000000,\"bytesTransferred\":2800000000,\"bytesRemaining\":200000000}]}]}"));
            server.start();

            SlskdClient client = new SlskdClient(server.url("/").toString(), "web", "password");
            Slsk slsk = new Slsk(client, List.of("flac", "mp3"));
            List<SlskdSearchResponse> responses = slsk.search("album", search -> { });
            assertNotNull(responses);
            assertEquals(1, responses.size());
            SlskdSearchResponse response = responses.get(0);
            assertEquals("peer", response.getUsername());
            assertEquals(3_000_000_000L, response.getQueueLength());
            assertEquals(1, response.getFiles().size());
            assertEquals(3_000_000_000L, response.getFiles().get(0).getSize());
            assertNotNull(response.getProgressBar());
            assertNotNull(response.getFiles().get(0).getProgressBar());

            response.getTableModel();
            Gson gson = new Gson();
            String cached = gson.toJson(response);
            assertFalse(cached.contains("progressBar"));
            assertFalse(cached.contains("tableModelDownload"));
            SlskdSearchResponse restored = gson.fromJson(cached, SlskdSearchResponse.class);
            assertNotNull(restored.getProgressBar());
            assertNotNull(restored.getFiles().get(0).getProgressBar());
            assertEquals(3_000_000_000L, restored.getFiles().get(0).getSize());

            assertTrue(client.postDownloads(response));
            SlskdDownloadFile download = client.getDownloads(response).directories.get(0).files.get(0);
            assertEquals(3_000_000_000L, download.size);
            assertEquals(2_500_000_000L, download.startOffset);
            assertEquals(2_800_000_000L, download.bytesTransferred);
            assertEquals(response.getFiles().get(0).getKey(), download.getKey());
            response.getFiles().get(0).update(download);

            server.takeRequest();
            server.takeRequest();
            server.takeRequest();
            server.takeRequest();
            server.takeRequest();
            RecordedRequest downloadRequest = server.takeRequest();
            assertEquals(3_000_000_000L, JsonParser.parseString(downloadRequest.getBody().readUtf8())
                    .getAsJsonArray().get(0).getAsJsonObject().get("size").getAsLong());
        }
    }
}
