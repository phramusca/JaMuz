package jamuz;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okio.Buffer;
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link AppVersionCheck}.
 *
 * Async coverage is achieved by calling the package-private
 * {@link AppVersionCheck#checkNewVersion()} directly (bypassing the scheduler)
 * with an injected {@link OkHttpClient} pointed at a {@link MockWebServer}.
 */
class AppVersionCheckTest {

    private static final String CURRENT_VERSION = "v1.0.0";

    @Test
    void constructor_callsOnCheckOnce() {
        ICallBackVersionCheck mockCallBack = mock(ICallBackVersionCheck.class);
        new AppVersionCheck(mockCallBack);
        verify(mockCallBack, times(1)).onCheck(any(AppVersion.class), any(String.class));
    }

    @Test
    void getAppVersion_returnsNonNull() {
        ICallBackVersionCheck mockCallBack = mock(ICallBackVersionCheck.class);
        AppVersionCheck checker = new AppVersionCheck(mockCallBack);
        assertNotNull(checker.getAppVersion());
    }

    @Test
    void checkNewVersion_withLatestRelease_upToDate_reportsNoUpdate() throws IOException {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse()
                .setBody("{\"tag_name\":\"" + CURRENT_VERSION + "\",\"assets\":[]}")
                .addHeader("Content-Type", "application/json"));
        server.start();

        AtomicReference<String> result = new AtomicReference<>();
        ICallBackVersionCheck cb = mock(ICallBackVersionCheck.class);
        doAnswer(inv -> { result.set(inv.getArgument(1)); return null; })
                .when(cb).onCheckResult(any(), anyString());

        AppVersionCheck checker = new AppVersionCheck(cb,
                new OkHttpClient(),
                server.url("/releases").toString().replaceAll("/$", ""),
                CURRENT_VERSION);

        checker.checkNewVersion();

        assertEquals("You are running the latest version.", result.get());
        server.shutdown();
    }

    @Test
    void checkNewVersion_withPreRelease_upToDate_reportsNoUpdate() throws IOException {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse()
                .setBody("[{\"tag_name\":\"" + CURRENT_VERSION + "\",\"assets\":[]}]")
                .addHeader("Content-Type", "application/json"));
        server.start();

        AtomicReference<String> result = new AtomicReference<>();
        ICallBackVersionCheck cb = mock(ICallBackVersionCheck.class);
        doAnswer(inv -> { result.set(inv.getArgument(1)); return null; })
                .when(cb).onCheckResult(any(), anyString());

        AppVersionCheck checker = new AppVersionCheck(cb,
                new OkHttpClient(),
                server.url("/releases").toString().replaceAll("/$", ""),
                CURRENT_VERSION);
        checker.includePreRelease = true;

        checker.checkNewVersion();

        assertEquals("You are running the latest version.", result.get());
        server.shutdown();
    }

    @Test
    void checkNewVersion_withNewVersionButNoAssets_reportsNoAssetFound() throws IOException {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse()
                .setBody("{\"tag_name\":\"v99.0.0\",\"assets\":[]}")
                .addHeader("Content-Type", "application/json"));
        server.start();

        AtomicReference<String> result = new AtomicReference<>();
        ICallBackVersionCheck cb = mock(ICallBackVersionCheck.class);
        doAnswer(inv -> { result.set(inv.getArgument(1)); return null; })
                .when(cb).onCheckResult(any(), anyString());

        AppVersionCheck checker = new AppVersionCheck(cb,
                new OkHttpClient(),
                server.url("/releases").toString().replaceAll("/$", ""),
                CURRENT_VERSION);

        checker.checkNewVersion();

        assertEquals("No asset found in release!", result.get());
        server.shutdown();
    }

    @Test
    void reportsHttpAndNetworkFailuresBeforeAnAssetExists() throws Exception {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setResponseCode(404).setBody("{\"message\":\"Not Found\"}"));
            server.start();
            ICallBackVersionCheck callback = mock(ICallBackVersionCheck.class);
            AppVersionCheck checker = new AppVersionCheck(callback, new OkHttpClient(),
                    server.url("/releases").toString().replaceAll("/$", ""), CURRENT_VERSION);
            checker.checkNewVersion();
            verify(callback).onCheckResult(any(), contains("HTTP 404"));
            assertNull(checker.getAppVersion().getAssetFile());
        }

        try (MockWebServer server = new MockWebServer()) {
            server.start();
            String url = server.url("/releases").toString().replaceAll("/$", "");
            server.shutdown();
            ICallBackVersionCheck callback = mock(ICallBackVersionCheck.class);
            AppVersionCheck checker = new AppVersionCheck(callback, new OkHttpClient(), url, CURRENT_VERSION);
            checker.checkNewVersion();
            verify(callback).onCheckResult(any(), contains("Version check failed"));
        }
    }

    @Test
    void reportsEmptyOrMalformedReleaseResponse() throws IOException {
        try (MockWebServer server = new MockWebServer()) {
            server.enqueue(new MockResponse().setBody("[]"));
            server.enqueue(new MockResponse().setBody("{\"message\":\"unexpected\"}"));
            server.start();
            ICallBackVersionCheck callback = mock(ICallBackVersionCheck.class);
            AppVersionCheck checker = new AppVersionCheck(callback, new OkHttpClient(),
                    server.url("/releases").toString().replaceAll("/$", ""), CURRENT_VERSION);
            checker.includePreRelease = true;
            checker.checkNewVersion();
            verify(callback).onCheckResult(any(), contains("No GitHub release found"));
            checker.includePreRelease = false;
            checker.checkNewVersion();
            verify(callback).onCheckResult(any(), contains("no tag_name"));
        }
    }

    @Test
    void downloadsExtractsAndOffersUpdateThenReusesCache(@TempDir Path temp) throws Exception {
        byte[] content = new byte[128 * 1024];
        new java.util.Random(1).nextBytes(content);
        Path payload = Files.write(temp.resolve("payload.txt"), content);
        Path archive = temp.resolve("release.7z");
        try (SevenZOutputFile output = new SevenZOutputFile(archive.toFile())) {
            output.putArchiveEntry(output.createArchiveEntry(payload.toFile(), "JaMuz/data/payload.txt"));
            output.write(Files.readAllBytes(payload));
            output.closeArchiveEntry();
        }
        byte[] bytes = Files.readAllBytes(archive);
        Field appPath = Jamuz.class.getDeclaredField("appPath");
        appPath.setAccessible(true);
        String oldPath = (String) appPath.get(null);
        appPath.set(null, temp.toString());
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            String release = "{\"tag_name\":\"v1.0.1\",\"assets\":[{\"name\":\"update.7z\","
                    + "\"size\":" + bytes.length + ",\"browser_download_url\":\"" + server.url("/update.7z") + "\"}]}";
            server.enqueue(new MockResponse().setBody(release));
            server.enqueue(new MockResponse().setChunkedBody(new Buffer().write(bytes), 97));
            server.enqueue(new MockResponse().setBody(release));
            ICallBackVersionCheck callback = mock(ICallBackVersionCheck.class);
            AppVersionCheck checker = new AppVersionCheck(callback, new OkHttpClient(),
                    server.url("/releases").toString().replaceAll("/$", ""), CURRENT_VERSION);

            checker.checkNewVersion();
            verify(callback).onDownloadProgress(any(), eq(100));
            verify(callback, atMost(101)).onDownloadProgress(any(), anyInt());
            verify(callback).onNewVersion(checker.getAppVersion());
            assertArrayEquals(content, Files.readAllBytes(temp.resolve("data/cache/system/update/v1.0.1/JaMuz/data/payload.txt")));

            checker.checkNewVersion();
            verify(callback, times(2)).onNewVersion(checker.getAppVersion());
            verify(callback, times(1)).onDownloadRequest(any());
            assertEquals(3, server.getRequestCount());
        } finally {
            appPath.set(null, oldPath);
        }
    }

    @Test
    void reportsInvalidArchiveAfterDownloadRatherThanOfferingUpdate(@TempDir Path temp) throws Exception {
        Field appPath = Jamuz.class.getDeclaredField("appPath");
        appPath.setAccessible(true);
        String oldPath = (String) appPath.get(null);
        appPath.set(null, temp.toString());
        try (MockWebServer server = new MockWebServer()) {
            server.start();
            byte[] invalidArchive = "not a 7z archive".getBytes(java.nio.charset.StandardCharsets.UTF_8);
            server.enqueue(new MockResponse().setBody("{\"tag_name\":\"v1.0.1\",\"assets\":[{\"name\":\"bad.7z\","
                    + "\"size\":" + invalidArchive.length + ",\"browser_download_url\":\"" + server.url("/bad.7z") + "\"}]}"));
            server.enqueue(new MockResponse().setBody(new Buffer().write(invalidArchive)));
            ICallBackVersionCheck callback = mock(ICallBackVersionCheck.class);
            AppVersionCheck checker = new AppVersionCheck(callback, new OkHttpClient(),
                    server.url("/releases").toString().replaceAll("/$", ""), CURRENT_VERSION);
            checker.checkNewVersion();
            verify(callback).onDownloadProgress(any(), eq(100));
            verify(callback).onCheckResult(any(), contains("Version check failed"));
            verify(callback, never()).onNewVersion(any());
        } finally {
            appPath.set(null, oldPath);
        }
    }
}
