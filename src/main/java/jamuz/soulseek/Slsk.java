/*
 * Copyright (C) 2012 phramusca <phramusca@gmail.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package jamuz.soulseek;

import jamuz.Jamuz;
import jamuz.Options;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang3.tuple.Pair;

/**
 * @author phramusca <phramusca@gmail.com>
 */
public class Slsk {

    private static final Duration SEARCH_POLL_INTERVAL = Duration.ofSeconds(1);
    /** Upper bound for polling until the API marks the search complete. */
    private static final Duration SEARCH_WAIT_MAX = Duration.ofMinutes(1);

    private final SlskdClient slskdClient;
    private final List<String> allowedExtensions;
    private final Base64 encoder = new Base64();

    /**
     * Wrapper for Soulseek CLI (https://github.com/aeyoll/soulseek-cli)
     *
     * @throws java.io.IOException
     * @throws jamuz.soulseek.SlskdClient.ServerException
     */
    public Slsk() throws IOException, SlskdClient.ServerException {
        Options options = new Options(Jamuz.getFile("Slsk.properties").getAbsolutePath());
        if (!options.read()) {
            throw new IOException("Could not read Slsk.properties");
        }
        slskdClient = SlskdClient.fromOptions(options);

        String extensions = Jamuz.getMachine().getOptionValue("files.audio");
        allowedExtensions = extensions != null ? Arrays.asList(extensions.split(",")) : new ArrayList<>();
    }

    Slsk(SlskdClient slskdClient, List<String> allowedExtensions) {
        this.slskdClient = slskdClient;
        this.allowedExtensions = allowedExtensions;
    }

    public List<SlskdSearchResponse> search(String query, ICallBackSearch callBackSearch) {
        try {
            SlskdSearchResult search = slskdClient.search(query);
            Instant deadline = Instant.now().plus(SEARCH_WAIT_MAX);
            while (!search.isComplete()) {
                if (Instant.now().isAfter(deadline)) {
                    Logger.getLogger(Slsk.class.getName()).log(Level.WARNING,
                            "search timed out after {0}: {1}", new Object[]{SEARCH_WAIT_MAX, query});
                    try {
                        slskdClient.deleteSearch(search.id());
                    } catch (IOException cleanupEx) {
                        Logger.getLogger(Slsk.class.getName()).log(Level.FINE, null, cleanupEx);
                    }
                    return null;
                }
                search = slskdClient.getSearch(search.id());
                callBackSearch.searching(search);
                TimeUnit.NANOSECONDS.sleep(SEARCH_POLL_INTERVAL.toNanos());
            }

            List<SlskdSearchResponse> searchResponses = slskdClient.getSearchResponses(search.id());

            // Sort, filter (authorized extensions), and group by path
            Map<String, List<SlskdSearchFile>> pathToFileMap = new HashMap<>();
            Map<String, SlskdSearchResponse> pathToResponseMap = new HashMap<>();
            for (SlskdSearchResponse searchResponse : searchResponses) {
                searchResponse.filterAndSortFiles(allowedExtensions);
                if (!searchResponse.getFiles().isEmpty()) {
                    for (SlskdSearchFile file : searchResponse.getFiles()) {
                        String path = file.getPath();
                        if (pathToFileMap.containsKey(path)) {
                            pathToFileMap.get(path).add(file);
                        } else {
                            List<SlskdSearchFile> fileList = new ArrayList<>();
                            fileList.add(file);
                            pathToFileMap.put(path, fileList);
                            pathToResponseMap.put(path, searchResponse.cloneWithoutFiles());
                        }
                    }
                }
            }
            List<SlskdSearchResponse> groupedResponses = new ArrayList<>();
            for (Map.Entry<String, List<SlskdSearchFile>> entry : pathToFileMap.entrySet()) {
                SlskdSearchResponse response = pathToResponseMap.get(entry.getKey());
                response.setFileCount(entry.getValue().size());
                response.setFiles(entry.getValue());
                response.setSearchText(query);
                groupedResponses.add(response);
            }
            slskdClient.deleteSearch(search.id());

            return groupedResponses;
        } catch (IOException | SlskdClient.ServerException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "search " + query, ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            Logger.getLogger(Slsk.class.getName()).log(Level.WARNING, null, ex);
        }
        return null;
    }

    /**
     * @return true if slskd is logged in to the Soulseek network
     * @throws IOException if the slskd API is not reachable
     * @throws jamuz.soulseek.SlskdClient.ServerException if the API refuses the request
     */
    boolean isNetworkConnected() throws IOException, SlskdClient.ServerException {
        return slskdClient.isServerLoggedIn();
    }

    /**
     * Asks slskd to connect to the Soulseek network and waits for the login.
     *
     * @return true if logged in before the timeout
     */
    boolean connectNetwork(Duration timeout) throws IOException, SlskdClient.ServerException {
        if (slskdClient.isServerLoggedIn()) {
            return true;
        }
        if (!slskdClient.connectServer()) {
            return false;
        }
        Instant deadline = Instant.now().plus(timeout);
        try {
            while (Instant.now().isBefore(deadline)) {
                TimeUnit.SECONDS.sleep(1);
                if (slskdClient.isServerLoggedIn()) {
                    return true;
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    boolean disconnectNetwork() throws IOException {
        return slskdClient.disconnectServer();
    }

    SlskdDownloadUser getDownloads(SlskdSearchResponse searchResponse) {
        try {
            return slskdClient.getDownloads(searchResponse);
        } catch (IOException | SlskdClient.ServerException ex) {
            Logger.getLogger(Slsk.class.getName()).log(Level.WARNING, null, ex);
        }
        return null;
    }

    boolean download(SlskdSearchResponse searchResponse) {
        try {
            return slskdClient.postDownloads(searchResponse);
        } catch (IOException | SlskdClient.ServerException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "download " + searchResponse.getSearchText(), ex);
        }
        return false;
    }

    boolean deleteDirectory(String base64subDir) {
        try {
            return slskdClient.deleteDirectory(base64subDir);
        } catch (IOException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "deleteDirectory " + base64subDir, ex);
        }
        return false;
    }

    boolean deleteTransfer(SlskdDownloadFile downloadFile) {
        try {
            return slskdClient.deleteTransfer(downloadFile.username, downloadFile.id);
        } catch (IOException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "deleteTransfer " + downloadFile.filename, ex);
        }
        return false;
    }

    boolean deleteTransfer(String username, SlskdSearchFile downloadFile) {
        try {
            return slskdClient.deleteTransfer(username, downloadFile.id);
        } catch (IOException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "deleteTransfer " + username + ", " + downloadFile.filename, ex);
        }
        return false;
    }

    boolean deleteFile(SlskdDownloadFile downloadFile) {
        try {
            return deleteFilename(downloadFile.filename, false);
        } catch (IOException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "deleteFile " + downloadFile.filename, ex);
        }
        return false;
    }

    boolean deleteFile(SlskdSearchFile searchFile) {
        try {
            return deleteFilename(searchFile.filename, searchFile.percentComplete < 100);
        } catch (IOException ex) {
            Jamuz.getLogger().log(Level.SEVERE, "deleteFile " + searchFile.filename, ex);
        }
        return false;
    }

    private boolean deleteFilename(String filename, boolean incomplete) throws IOException {
        Pair<String, String> directory = getDirectory(filename);
        String subDirectoryName = directory.getLeft();
        String fileOnlyName = directory.getRight();
        String base64File = encoder.encodeToString(FilenameUtils.concat(subDirectoryName, fileOnlyName).getBytes());

        if (incomplete) {
            return slskdClient.deleteIncompleteFile(base64File);
        } else {
            return slskdClient.deleteFile(base64File);
        }
    }

    public static Pair<String, String> getDirectory(String filename) {
        String[] split = filename.split("\\\\");
        return Pair.of(split[split.length - 2], split[split.length - 1]);
    }

    boolean rescanShares() {
        try {
            return slskdClient.putShareScan();
        } catch (IOException ex) {
            Logger.getLogger(Slsk.class.getName()).log(Level.SEVERE, null, ex);
        } catch (SlskdClient.ServerException ex) {
            Logger.getLogger(Slsk.class.getName()).log(Level.SEVERE, null, ex);
        }
        return false;
    }
}
