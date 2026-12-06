package jamuz.soulseek;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.tuple.Pair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the static pure-logic methods of {@link Slsk} without requiring a live slskd server.
 */
class SlskTest {

    @Test
    void getDirectory_extractsParentAndFilenameFromBackslashPath() {
        Pair<String, String> result = Slsk.getDirectory("user\\Music\\Album\\song.mp3");
        assertEquals("Album", result.getLeft());
        assertEquals("song.mp3", result.getRight());
    }

    @Test
    void getDirectory_worksWithDeepPath() {
        Pair<String, String> result = Slsk.getDirectory("share\\a\\b\\c\\track.flac");
        assertEquals("c", result.getLeft());
        assertEquals("track.flac", result.getRight());
    }

    @Test
    void getDirectory_worksWithTwoSegments() {
        Pair<String, String> result = Slsk.getDirectory("folder\\file.mp3");
        assertEquals("folder", result.getLeft());
        assertEquals("file.mp3", result.getRight());
    }

    @Test
    void importsMountedDownloadsAndRejectsMissingFiles(@TempDir Path temp) throws IOException {
        Path downloads = Files.createDirectory(temp.resolve("downloads"));
        Path album = Files.createDirectory(downloads.resolve("Album"));
        Path destination = Files.createDirectory(temp.resolve("destination"));
        SlskdSearchResponse response = new SlskdSearchResponse();
        response.setUsername("user");
        response.setSearchText("query");
        response.setFiles(List.of(new SlskdSearchFile("Album\\song.mp3", 0, 0, 4)));
        SlskdDownloadFile file = new SlskdDownloadFile();
        file.filename = "Album\\song.mp3";
        Map<String, SlskdDownloadFile> files = Map.of("song", file);

        assertThrows(IOException.class, () -> PanelSlsk.copyCompletedFiles(response, files, downloads.toString(), destination.toString()));
        Files.writeString(album.resolve("song.mp3"), "song");
        PanelSlsk.copyCompletedFiles(response, files, downloads.toString(), destination.toString());
        try (var paths = Files.walk(destination)) {
            Path imported = paths.filter(Files::isRegularFile).findFirst().orElseThrow();
            assertEquals("song", Files.readString(imported));
            Files.writeString(imported, "xxxx");
            PanelSlsk.copyCompletedFiles(response, files, downloads.toString(), destination.toString());
            assertEquals("song", Files.readString(imported));
        }
    }
}
