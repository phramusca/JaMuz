/*
 * Copyright (C) 2023 phramusca <phramusca@gmail.com>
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
package jamuz;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 *
 * @author phramusca <phramusca@gmail.com>
 */
public class AppVersionCheck {

    public static final String UP_TO_DATE = "You are running the latest version.";
    static final String GITHUB_RELEASES_BASE_URL =
            "https://api.github.com/repos/phramusca/jamuz/releases";

    private final ICallBackVersionCheck callBackVersionCheck;
    private final AppVersion appVersion;
    boolean includePreRelease = false;
    private ScheduledExecutorService scheduler;
    final OkHttpClient httpClient;
    final String releasesBaseUrl;

    /**
     *
     * @param callBackVersionCheck
     */
    public AppVersionCheck(ICallBackVersionCheck callBackVersionCheck) {
        this(callBackVersionCheck, new OkHttpClient(), GITHUB_RELEASES_BASE_URL,
                "v" + Main.class.getPackage().getImplementationVersion());
    }

    /** Package-private constructor for testing with injected client, URL and version. */
    AppVersionCheck(ICallBackVersionCheck callBackVersionCheck,
                    OkHttpClient httpClient,
                    String releasesBaseUrl,
                    String currentVersion) {
        this.callBackVersionCheck = callBackVersionCheck;
        this.httpClient = httpClient;
        this.releasesBaseUrl = releasesBaseUrl;
        appVersion = new AppVersion(currentVersion, "Unknown");
        callBackVersionCheck.onCheck(appVersion, "");
    }

    public void start(boolean includePreRelease) {
        this.includePreRelease = includePreRelease;
        new Thread() {
            @Override
            public void run() {
                if (scheduler != null && !scheduler.isShutdown()) {
                    shutdownScheduler();
                }
                callBackVersionCheck.onCheck(appVersion, "Initiating ...");
                scheduler = Executors.newSingleThreadScheduledExecutor();
                long initialDelay = 0; // Delay before the first run (0 for immediate execution)
                long period = 24 * 60 * 60; // 24 hours in seconds
                scheduler.scheduleAtFixedRate(() -> checkNewVersion(), initialDelay, period, TimeUnit.SECONDS);
            }
        }.start();
    }

    void shutdownScheduler() {
        try {
            scheduler.shutdown();
            scheduler.awaitTermination(30, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    void checkNewVersion() {
        try {
            callBackVersionCheck.onCheck(appVersion, "Checking for new version ...");
            JsonArray assets = fetchReleaseAssets(httpClient);
            if (appVersion.isNewVersion()) {
                handleNewVersion(httpClient, assets);
            } else {
                callBackVersionCheck.onCheckResult(appVersion, UP_TO_DATE);
            }
        } catch (IOException | RuntimeException ex) {
            Jamuz.getLogger().log(Level.WARNING, "Version check failed", ex);
            String errorMessage = ex.getLocalizedMessage();
            if (errorMessage == null || errorMessage.isEmpty()) {
                errorMessage = ex.getClass().getName() + ": " + ex.getMessage();
            }
            callBackVersionCheck.onCheckResult(appVersion, "Version check failed: " + errorMessage);
        }
    }

    private JsonArray fetchReleaseAssets(OkHttpClient client) throws IOException {
        Request request = new Request.Builder()
                .url(includePreRelease
                        ? releasesBaseUrl + "?per_page=1&page=1"
                        : releasesBaseUrl + "/latest")
                .build();
        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("GitHub releases request failed: HTTP " + response.code() + " " + response.message());
            }
            String responseBody = response.body().string();
            Gson gson = new Gson();
            JsonObject releaseData;
            if (includePreRelease) {
                JsonArray releasesArray = gson.fromJson(responseBody, JsonArray.class);
                if (releasesArray == null || releasesArray.isEmpty()) {
                    throw new IOException("No GitHub release found");
                }
                releaseData = releasesArray.get(0).getAsJsonObject();
            } else {
                releaseData = gson.fromJson(responseBody, JsonObject.class);
            }
            if (releaseData == null || !releaseData.has("tag_name") || releaseData.get("tag_name").isJsonNull()) {
                throw new IOException("GitHub release response has no tag_name");
            }
            JsonElement assets = releaseData.get("assets");
            if (assets == null || !assets.isJsonArray()) {
                throw new IOException("GitHub release response has no assets array");
            }
            appVersion.setLatestVersion(releaseData.get("tag_name").getAsString());
            return assets.getAsJsonArray();
        }
    }

    private void handleNewVersion(OkHttpClient client, JsonArray assets) throws IOException {  // client kept for download
        if (!assets.isEmpty()) {
            callBackVersionCheck.onCheck(appVersion, "Getting new version ...");
            String downloadURL = assets.get(0).getAsJsonObject().get("browser_download_url").getAsString();
            String assetName = assets.get(0).getAsJsonObject().get("name").getAsString();
            File assetFile = Jamuz.getFile(assetName, "data", "cache", "system", "update", appVersion.getLatestVersion());
            int size = assets.get(0).getAsJsonObject().get("size").getAsInt();
            appVersion.setAsset(assetFile, size);
            if (appVersion.isAssetValid()) {
                processValidAsset();
            } else {
                downloadAndProcessAsset(client, downloadURL, assetFile);
            }
        } else {
            callBackVersionCheck.onCheckResult(appVersion, "No asset found in release!");
        }
    }

    private void processValidAsset() throws IOException {
        if (!appVersion.isUnzippedAssetValid()) {
            appVersion.unzipAsset(callBackVersionCheck);
        }
        callBackVersionCheck.onCheck(appVersion, "Verifying extracted update ...");
        if (appVersion.isUnzippedAssetValid()) {
            callBackVersionCheck.onNewVersion(appVersion);
        } else {
            Jamuz.getLogger().warning("Extracted update verification failed: " + appVersion.getAssetFile());
            callBackVersionCheck.onCheckResult(appVersion, "Unzip failed.");
        }
    }

    private void downloadAndProcessAsset(OkHttpClient client, String downloadURL, File assetFile) throws IOException {
        callBackVersionCheck.onDownloadRequest(appVersion);
        Request downloadRequest = new Request.Builder().url(downloadURL).build();
        try (Response downloadResponse = client.newCall(downloadRequest).execute()) {
            if (!downloadResponse.isSuccessful()) {
                throw new IOException("Update download failed: HTTP " + downloadResponse.code() + " " + downloadResponse.message());
            }
            try {
                downloadAsset(downloadResponse, assetFile);
                if (!appVersion.isAssetValid()) {
                    throw new IOException("Downloaded update size does not match the release asset");
                }
            } catch (IOException ex) {
                if (assetFile.exists() && !assetFile.delete()) {
                    Jamuz.getLogger().warning("Could not remove incomplete update: " + assetFile);
                }
                throw ex;
            }
            processValidAsset();
        }
    }

    private void downloadAsset(Response downloadResponse, File assetFile) throws IOException {
        long fileSize = appVersion.getAssetSize();
        long bytesRead = 0;
        int bufferSize = 8 * 1024; // 8 KB buffer
        byte[] buffer = new byte[bufferSize];
        InputStream inputStream = downloadResponse.body().byteStream();
        int lastProgress = -1;
        try (FileOutputStream outputStream = new FileOutputStream(assetFile)) {
            int read;
            callBackVersionCheck.onDownloadStart();
            while ((read = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, read);
                bytesRead += read;
                int progress = fileSize > 0 ? (int) Math.min(100, (bytesRead * 100) / fileSize) : 0;
                if (progress != lastProgress) {
                    callBackVersionCheck.onDownloadProgress(appVersion, progress);
                    lastProgress = progress;
                }
            }
        }
    }

    public AppVersion getAppVersion() {
        return appVersion;
    }
}
