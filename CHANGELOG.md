# JaMuz change log

## v0.7.7-beta5

- **Soulseek / slskd (beta)**: in external mode, Connect/Disconnect now really connects slskd to / disconnects it from the Soulseek network, and an already connected slskd (or running Docker container) is detected at startup. Options stay editable in external mode. Distinct error messages for an unreachable slskd API versus slskd not connected to Soulseek.

## v0.7.7-beta4

- **Soulseek / slskd (beta)**: clearer options with an explicit choice between "Managed by JaMuz (Docker)" and "External slskd (already running)". In external mode the panel shows Connect/Disconnect, and searches and downloads use the panel connection, with a clear message when not connected.

## v0.7.7-beta3

- **Update checker**: report GitHub and download errors instead of remaining stuck; keep the interface responsive and offer the update after extraction and verification.
- **Soulseek**: fix search responses failing to load on modern Java, report search errors, and support files larger than 2 GiB.

## v0.7.7-beta2

- **Soulseek / slskd (beta)**: optionally connect to an existing slskd instead of managing a Docker container. In Soulseek options, enable external slskd and enter its web URL, web login credentials (not the Soulseek account), and the local mount of its downloads directory. The instance must already be running, with remote file management enabled; the downloads directory must be mounted locally with the same subfolder structure as slskd uses. JaMuz imports completed downloads from this mount and removes them from slskd after copying. If a file is unavailable, it is not removed. Credentials are stored in plain text in `Slsk.properties`; use HTTPS or a trusted network. Start/Stop connects/disconnects JaMuz without starting or stopping the external instance. Local Docker management remains the default.
- **Soulseek / Docker**: update the default slskd image tag to `0.26.0`.

### Unit tests & code quality

#### Extended test coverage (+160 tests, 666 total)

- Full migration from JUnit 4 to **JUnit 5** for all existing tests
- In-depth coverage on ~35 classes (`AppVersionCheck`, `ReleaseMB`, `MyVideoAbstract`, `SlskdDocker`, `Book`, `VideoMovie`, `VideoTvShow`, `IconBuffer`, `Options`, etc.)
- Product bug fixes discovered during testing: NPE in `ReleaseMB.getCoverList()`, missing imports in `Main.java`

#### Architecture refactoring: removal of `Popup` from non-GUI classes

- All `Popup.error()` calls in utilities and services replaced with `Jamuz.getLogger().log()`
- Better separation of concerns: UI popups remain in GUI classes and unit tests are no longer blocked by UI popups

#### `AppVersionCheck` now fully testable

- Injection of `OkHttpClient` and base URL for tests
- Isolated tests via `MockWebServer` (no network dependency, `@Disabled` removed)

## v0.7.7-beta1

### What's new ?

- **Soulseek / slskd**: exclude folders from the shared music library (`slsk.shared.exclude` in Soulseek options / `Slsk.properties`; passed into the Docker container for `SLSKD_SHARED_DIR`).

- Also: OkHttp 5 / TheMovieDb library compatibility, and timeouts for Soulseek search and Docker health wait.

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

## v0.7.6

### What's new ?

- **Soulseek / Docker**: pull the image only when it is missing locally; optional tag override via `slsk.docker.image.tag` in the user’s `Slsk.properties` beside the JAR.
- **Soulseek logs**: log text size cap and Swing updates on the EDT to reduce UI freezes.
- **Cover cache**: avoid writing the “no cover” placeholder into the on-disk cache.
- **Playback**: mplayer error handling and HDMI on Raspberry Pi.

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

## v0.7.5

### What's new ?

- **Database schema upgrade**: migrations run on the **same JDBC connection** (no external `sqlite3`); SQL errors are no longer ignored.
- **Upgrade logging**: append-only `logs/schema_upgrade.log` (steps, SQL preview, failures); backup path and log file mentioned in the confirmation dialog.
- **Backup before upgrade**: copy under `logs/` (`*_schema_backup_*.db`), prefer **`VACUUM INTO`**, fallback file copy after WAL checkpoint; upgrade aborts if backup fails.
- **UI**: non-modal progress window during schema upgrade (no “frozen app” effect).
- **Recovery**: auto-fix `versionHistory` row with missing `upgradeEnd`; `DateTime` null-safe on NULL dates.

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

## v0.7.4

### What's new ?

- Fix audio output selection (linux); per-machine options `audio.main.output` / `audio.preview.output` (DB schema v3, migration `data/system/sql/3.sql`).
- In-place upgrade: ships refreshed `update_linux.sh` / `update_windows.ps1` (missing `update_*.csv` treated like empty; `nullglob`).
- GitHub Actions: draft release with assets, then publish (compatible with immutable releases).

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

## v0.7.2

### What's new ?

- **Update mechanism**: One CSV per version step (like DB migrations); scripts skip Copy when source is missing and Remove when path is missing (e.g. 0.7.0 → 0.7.2 without test data in package). Local workflow: copy dist to Windows only when under WSL (/mnt/c).
- **Remote control (SSE)**: Reactivated; heartbeat and timeout; authentication and client login; fix playing song and disconnect; display remote connection; send idFile and position/length; proper JSON handling.
- **ProcessMerge**: Play counter updated only when lastPlayed changed.
- **Error handling**: DAO layer refactor — log + throw on SQLException; popups only in UI; callbacks for ProcessMerge/ProcessSync (showInfo/Warning/Error).
- **Database / DAO**: Try-with-resources and PreparedStatement usage; DaoClientWrite, DaoDeviceWrite, DaoFileWrite, DaoPathWrite, DaoOption, DaoPlaylist, DaoSchema, DaoTag, etc. refactored; lock() for DB access.
- **Soulseek**: SlskdClient with Gson; Slskd* unit tests; Docker check; UI adjustments.
- **Version check**: AppVersion and AppVersionCheck refactor; OkHttp for release fetch; unit tests.
- **Unit tests**: DaoFile, DaoDevice, DaoClient, DaoPlaylist, DaoOption, DaoGenre, DaoPath, DaoPlayCounter, DaoListModel; FileInfoIntTest; DeviceFileTest; Slskd* tests.
- Translation updates, fixes, cleanup.

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

> Compatible with JaMuz Android v0.5.x minimum

## v0.7.1

### What's new ?

- Minor, moved data files.

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

> Compatible with JaMuz Android v0.5.x minimum

## v0.7.0

### What's new ?

- Version check and auto-update
- Jamuz Android sync:
  - API 2.0 : add model as name (called by Jamuz Android since v0.6.6)
  - New option to activate new clients by default
  - Combobox to select IP
  - Send current playlist name to remote
- Dependencies check (metaflac, mp3gain, mplayer) on linux (as windows executables are already included in package)
- Soulseek support (using [slskd](https://github.com/slskd/slskd). Also, please refer to Soulseek's [rules](https://www.slsknet.org/news/node/681))
- Keyboard shortcuts documented in options panel (though present since the beginning)
- Translation updates
- Various fixes
- Moved to maven
- New release process with github actions

### Package content

| Path                 | Incl. | Description                                                                                       |
| -------------------- | ----- | ------------------------------------------------------------------------------------------------- |
| /data/cache          | No    | Cache folder. You can remove it, files will be re-created.                                        |
| /data/icon/genre     | Yes   | Genre icons. You can add more.                                                                    |
| /data/icon/tag       | Yes   | Tag icons. You can add more.                                                                      |
| /data/system         | Yes   | System files. You should not touch this.                                                          |
| /data/AudioLinks.txt | Yes   | You can edit links to your favorite audio information providers.                                  |
| /data/BookLinks.txt  | Yes   | You can edit links to your favorite book information providers.                                   |
| /data/VideoLinks.txt | Yes   | You can edit links to your favorite video information providers.                                  |
| /data/Patterns.txt   | No    | Saved patterns for music file scanner. If you want to clean it up.                                |
| /doc                 | Yes   | Includes sample JaMuz.xml.                                                                        |
| /logs                | No    | LOG files (and databases backups).                                                                |
| ***/JaMuz.db***      | Yes   | ***Your new music library (back it up regularly !)***.                                            |
| ***/JaMuz.jar***     | Yes   | ***Program itself*** (*on linux, set execution permission*).                                      |
| /JaMuz.properties    | Yes   | Configuration file (avoid manual edition).                                                        |
| /JaMuz.xml           | No    | Configuration file (optional). Used to setup your database location. See /doc/JaMuz.xml template. |
| /myMovieDb.db        | Yes   | Database for Video tab.                                                                           |
| /Slsk.properties     | Yes   | Configuration file for slskd (avoid manual edition).                                              |

***Compatible with JaMuz Remote v0.5.x minimum***

## v0.6.0

***Compatible with JaMuz Remote v0.5.x minimum***

### What's new ?

- Contextual menus reviewed and fixed
- Client edition menu reviewed and fixed
- Player info panel reviewed and fixed
- Various bug fixes
- Cover hash SHA-256
- Compatible with JaMuz Remote v0.5.x minimum
- Fix default options: NO MORE auto convertions (wma:mp3,ogg:mp3,m4a:mp3,mpc:mp3) and files deletion (db,ini,txt,m3u,pls,htm,html,doc,nfo,url,sfv,wpl,sfk)

### Package content

| Path              | Description                                           |
| ----------------- | ----------------------------------------------------- |
| /data             | Data files (configurable)                             |
| /doc              | Documentation                                         |
| /lib              | Required libraries                                    |
| /logs             | LOG files (and databases backups)                     |
| ***/JaMuz.db***   | ***Your new music library (back it up regularly !)*** |
| /JaMuz.jar        | Program itself                                        |
| /JaMuz.properties | Configuration file                                    |
| /JaMuz.sh         | Linux launch script                                   |
| /myMovieDb.db     | Database fro Video tab                                |
| /JaMuz.xml        | Configuration file (optional). See template in /doc   |

## v0.5.1

***Compatible with JaMuz Remote v0.5.x minimum***

### What's new ?

- Various fixes
- Translations updates
- Database updates handled. Support from 0.5.0

### Package content

| Path              | Description                                           |
| ----------------- | ----------------------------------------------------- |
| /data             | Data files (configurable)                             |
| /doc              | Documentation                                         |
| /lib              | Required libraries                                    |
| /logs             | LOG files (and databases backups)                     |
| ***/JaMuz.db***   | ***Your new music library (back it up regularly !)*** |
| /JaMuz.jar        | Program itself                                        |
| /JaMuz.properties | Configuration file                                    |
| /JaMuz.sh         | Linux launch script                                   |
| /myMovieDb.db     | Database fro Video tab                                |
| /JaMuz.xml        | Configuration file (optional). See template in /doc   |

## v0.5.0-beta

***Compatible with JaMuz Remote v0.5.x minimum***

### What's new ?

- Improved Check process:
  - Improved duplicates handling:
  - Ability to replace a duplicate
  - Buttons "None are duplicates" "Not a duplicate"
    - Apply file pattern to KO too
    - Shrink covers to 1000x1000 pixels
    - Button to set disc and track numbers
- Improved Remote Sync:
  - New sync process using java-express
    - Full library synced and ability to download track(s) from JaMuz Remote
    - Ability to transcode to MP3
- Popup menu in playlists (with new items)
  - AcoustId (Alpha)
- CopyRight filter
- Various bug fixes
- New translation: Portuguese. Others updated.
- Compatible with JaMuz Remote v0.5.x minimum

### Package content

| Path              | Description                                           |
| ----------------- | ----------------------------------------------------- |
| /data             | Data files (configurable)                             |
| /doc              | Documentation                                         |
| /lib              | Required libraries                                    |
| /logs             | LOG files (and databases backups)                     |
| ***/JaMuz.db***   | ***Your new music library (back it up regularly !)*** |
| /JaMuz.jar        | Program itself                                        |
| /JaMuz.properties | Configuration file                                    |
| /JaMuz.sh         | Linux launch script                                   |
| /myMovieDb.db     | Database fro Video tab                                |
| /JaMuz.xml        | Configuration file (optional). See template in /doc   |

## v0.4.1-beta

***Compatible with JaMuz Remote v0.4.x only***

### What's new ?

- Better duplicate searching
- Auto set number of check processes based on available threads.
- Scanner: WordUtils (::C ::l ...) + legend
- Sync user tags with guayadeque and mixxx
- Support kodi profiles in source options
- FLAC support by default
- Various and many fixes
- Remove MB wait (good idea ?)

### Package content

| Path              | Description                                           |
| ----------------- | ----------------------------------------------------- |
| /data             | Data files (configurable)                             |
| /doc              | Documentation                                         |
| /lib              | Required libraries                                    |
| /logs             | LOG files (and databases backups)                     |
| ***/JaMuz.db***   | ***Your new music library (back it up regularly !)*** |
| /JaMuz.jar        | Program itself                                        |
| /JaMuz.sh         | Linux launch script                                   |
| /JaMuz.properties | Configuration file                                    |
| /JaMuz.xml        | Configuration file (optional)                         |

## v0.4.0-beta

***Compatible with JaMuz Remote v0.4.x only***

### What's new ?

- Sync improved and easy setup
- New translation (Portuguese (Brazil))

### Package content

| Path              | Description                                           |
| ----------------- | ----------------------------------------------------- |
| /data             | Data files (configurable)                             |
| /doc              | Documentation                                         |
| /lib              | Required libraries                                    |
| /logs             | LOG files (and databases backups)                     |
| ***/JaMuz.db***   | ***Your new music library (back it up regularly !)*** |
| /JaMuz.jar        | Program itself                                        |
| /JaMuz.sh         | Linux launch script                                   |
| /JaMuz.properties | Configuration file                                    |
| /JaMuz.xml        | Configuration file (optional)                         |

## v0.3.0-beta

***Compatible with JaMuz Remote v0.3.x only***

### What's new ?

- Log cleanup feature
- Sync fixes
- New and improved translations

### Package content

| Path              | Description                                           |
| ----------------- | ----------------------------------------------------- |
| /data             | Data files (configurable)                             |
| /doc              | Documentation                                         |
| /lib              | Required libraries                                    |
| /logs             | LOG files (and databases backups)                     |
| ***/JaMuz.db***   | ***Your new music library (back it up regularly !)*** |
| /JaMuz.jar        | Program itself                                        |
| /JaMuz.sh         | Linux launch script                                   |
| /JaMuz.properties | Configuration file                                    |
| /JaMuz.xml        | Configuration file (optional)                         |

## v0.2.2-beta

***Compatible with JaMuz Remote v0.2.x only***

### What's new ?

- Remote: merge progress in table
- Video: cleanup feature, renaming fixed, stable
- Books: fixes, stable

## v0.2.1-beta

***Compatible with JaMuz Remote v0.2.x only***

### What's new ?

- Move merge with JaMuz Remote to Remote panel.

## v0.2.0-beta

***Compatible with JaMuz Remote v0.2.x only***

### What's new ?

- Lot of changes.

## v0.1.0-beta

**Deprecated**

2nd release, first beta version

## v0.0.24-alpha

**Deprecated**

- Alpha
- 1st released version

## Previous releases, before github

### 0.0.22

- Check: multi-thread + bug fix

### 0.0.21

- Raccourcis clavier (MultiRemote). Check actions. Video: support notes séries. Débuggé sync et merge.

### 0.0.20

- Vidéo: support séries télé, liens externes, filtres. Check: MANUAL action. Lyrics editor.

### 0.0.19

- Ajout support TheMovieDb dans Videos + divers

### 0.0.18

- Ajout test junit, stabilisation merge, video, stats tabs. Removed Best Of tab

### 0.0.17

- Check: analyse auto. Video: fini (ou presque)

### 0.0.16

- Correction problème de merge avec appareil quand chemin changé dans JaMuz

### 0.0.15

- Debug lecteur et améliorations partie vidéo

### 0.0.14

- Améliorations onglet Choisir

### 0.0.13

- Amélioration sélecteur pochettes (onglet Vérifier)

### 0.0.12

- Qq trucs, à lister

### 0.0.11

- Qq trucs, à lister, voir VERSION.txt

### 0.0.10

- Onglet choisir: Album coloré selon le check ET menu popup

### 0.0.9

- Bug fix

### 0.0.8

- Qq trucs, à lister

### 0.0.7

- Amélioration vitesse copie pour synchro vers appareil (batch base de données)

### 0.0.6

- Ajout IHM pour affichage plein écran sur 2ème écran, et autres améliorations

### 0.0.5

- Correction problème vérification dossiers

### 0.0.4

- Finalisation suport playlist et device, vérification albums, et autres améliorations

### 0.0.3

- Ajout synchro vers appareil et nombreuses améliorations

### 0.0.2

- Amélioration du Check, notamment ajout du "Check library"

### 0.0.1

- Première version avec le numéro de version dans le titre (MANIFEST)

### 0.0.0

- Première version (sans numéro)
