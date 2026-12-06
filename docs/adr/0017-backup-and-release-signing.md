# 0017 An encrypted backup, and release builds signed with Velvet's own key

Status: Accepted (2026-11-24). ADR 0006 (Tink for the secrets at rest, DataStore, Room) stands; this adds a second
encryption for one purpose: a file that leaves the device.

## Context
The owner's phone runs an optimized build of `codes.afk.velvet` signed with the **debug** key, so every build so far
updated it in place. A real release needs its own key, and Android lets an app be updated only by a build signed with
the same key: moving to the release takes one uninstall. Uninstalling wipes everything Velvet holds, and the most
painful part cannot come back from anywhere else: the add-ons' links (their configuration and credentials, encrypted
with a Keystore key that dies with the app), then the settings, My List and where each video was stopped.

Android's own backup cannot carry it: `allowBackup` is off on purpose (the Tink keyset is wrapped by a Keystore key that
is never backed up, so a restored copy would be unreadable), and nothing may leave the device unencrypted.

## Decision
### Backup and restore
- **Settings → Backup** (the phone; the About group's row pushes the page): *Create a backup* asks for a passphrase
  twice (at least 10 characters, shown masked with a reveal), then the system's document picker for where the file goes
  (`ACTION_CREATE_DOCUMENT`); *Restore from a backup* asks the picker for the file (`ACTION_OPEN_DOCUMENT`), then the
  passphrase once, on a sheet that says it replaces what is on the device. The Storage Access Framework gives a grant
  for that one document: Velvet holds no storage permission. The page shows the last backup made here (when, the file's
  name, how many add-ons), never a link. The TV has no page: Fire OS has no document picker. (Amended 2026-12-06: the
  TV has the page, and a device with no picker keeps backups in Velvet's own folder; see below.)
- **What it holds** (`BackupData`): every installed add-on in its order, with its manifest link, whether it is the
  AIOStreams add-on and whether it is on; the preferences; the player's choices; the recent searches; the watchlist and
  all the watch progress (Room); how the add-ons have been answering (trivially carried). Not the caches (manifests,
  catalogs, titles, the quality videos are offered in), which fill again, and not the record of the last backup, which
  is about this device. The AIOStreams account is not carried: nothing in the app sets it yet; it joins the payload as
  an optional field when something does.
- **The payload** is versioned JSON: `{"format":"velvet-backup","version":1,"created":"<ISO-8601>","data":{…}}`, with
  its own names (`AddonJson`, `PreferencesJson`, …), not the stores'. Within version 1 it is read leniently: an unknown
  field is skipped, a missing one takes its default, an unknown choice falls back as the stores' do. A later version is
  refused ("a newer Velvet made this backup"); a part that does not read (a link that is not one) makes the whole
  backup damaged. A new preference is a new optional field, and the version stays 1: the subtitle style is
  `PreferencesJson.subtitleStyle`, and a backup made before it restores the default style.
- **The file** (`.velvet`), with the JDK's `javax.crypto` only (no new dependency; Tink stays for the secrets at rest):
  ```
  "VELVETBK" (8) · version 1 (1) · KDF 1 = PBKDF2-HMAC-SHA256 (1) · iterations (4, big-endian) ·
  salt length 16 (1) · salt (16) · nonce length 12 (1) · nonce (12) ·
  the payload encrypted with AES-256-GCM, its 128-bit tag at the end · SHA-256 of everything before it (32)
  ```
  The key is PBKDF2-HMAC-SHA256 of the passphrase (UTF-8, Unicode NFC so every keyboard spells it alike) over a random
  16-byte salt, 600,000 iterations (OWASP 2023); the 12-byte nonce is random; the header is the cipher's associated
  data, so changing any of it fails the tag. The trailing SHA-256 is no secret and no help to a guesser (every guess
  still costs the 600,000 rounds); it tells a file damaged on its way from a wrong passphrase, so each gets its own
  sentence. Only the magic and the version are read before it: a newer Velvet may lay out the rest otherwise. A file
  asking for more than 10,000,000 iterations is damaged, not a reason to keep the phone busy for minutes.
- **One transaction.** A restore reads, decrypts and decodes the whole file before it writes anything: a wrong
  passphrase, a damaged file, a newer version or an unreadable document changes nothing and says so in one sentence.
  It then writes the database's two tables in one Room transaction and each store in turn; should the device fail part
  way, what was there is written back (`DeviceBackup`). The caches of add-ons the backup does not have are forgotten,
  the restored add-ons' manifests are asked for, and the app goes home.
- **Secrets.** The links are only ever in the ciphertext and in memory (`AddonJson` prints nothing); the passphrase is
  in the sheet's fields and the `CharArray` handed down, which the repository wipes, and the key is wiped once used.
  Nothing about a backup is logged but counts.

### Release signing
- The application convention plugin signs `release` with a `release` signing config read from four Gradle properties
  or environment variables: `VELVET_RELEASE_STORE_FILE`, `VELVET_RELEASE_STORE_PASSWORD`, `VELVET_RELEASE_KEY_ALIAS`,
  `VELVET_RELEASE_KEY_PASSWORD`. They live in `~/.gradle/gradle.properties` (outside the repository), never in
  `local.properties`; the keystore lives in `~/.velvet/release.jks`. The owner makes the key (a 4096-bit RSA key valid
  for 100 years, `docs/release.md`); no agent makes, reads or prints a keystore or its passwords.
- With none of them set, `assembleRelease` builds an unsigned APK and says how to sign it in one line; `check` and CI
  never need them. With some but not all set, the build stops and names the missing ones (never a value).
- R8 stays as the profile variant proved it: `profile` is `initWith(release)`, so release has exactly its shrinking,
  optimisation and keep rules, without the profile's identity, `profileable` and loopback cleartext.

### Restore on a new device (2026-11-24)
- A fresh install opens on Setup, which would otherwise lead nowhere: it now has Settings (top right, the same circle as
  Home's) and, on the phone, a frost pill, *Restore from a backup*, over Add. The pill opens the Backup page on its
  file picker (`Backup(restore = true)`), then the passphrase sheet; a restore ends on Home as from Settings. The TV
  has Settings only (no Backup page; amended 2026-12-06, below: the TV has *Restore from a backup* too). A Setup
  opened to add one more add-on has neither.
- The app follows whether add-ons exist: the first add-on arriving (added or restored) while Settings or Backup is
  over the first Setup takes the app to Home. Removing every add-on does not move the viewer; the next start opens on
  Setup, which reaches Settings and a restore, so nobody is trapped.

### A device with no document picker (2026-12-06)
- **Why.** Moving the owner's setup from the phone to the TV needs a restore on the TV, and the TVs have no picker:
  on the Sony Bravia (Android TV 9) nothing answers `ACTION_OPEN_DOCUMENT` or `ACTION_GET_CONTENT`, and
  `ACTION_CREATE_DOCUMENT` reaches only `com.google.android.tv.frameworkpackagestubs/.Stubs$DocumentsStub`, which does
  nothing; Fire OS has none either.
- **Telling.** A device has a picker when both `ACTION_OPEN_DOCUMENT` (any type) and `ACTION_CREATE_DOCUMENT`
  (`application/octet-stream`), as the Backup page asks for them, resolve to an activity that is not a known stub
  (`DocumentPicker`, the package manager asked off the main thread). The data module's manifest declares those two
  intents in `<queries>`, so Android 11 and later let it see the picker: no permission. Where there is a picker (the
  phones) nothing changes.
- **Velvet's folder.** Where there is none, backups live in `Context.getExternalFilesDir("backups")`, on shared storage
  at `Android/data/<package>/files/backups` (no permission from API 19; `adb push` and a file manager reach it). It goes
  with the app on uninstall, so a backup made there for an uninstall (the switch to the release key) is copied off the
  device first (`adb pull`). On Android 9 an app with storage access can read the folder, as it can Downloads: what is
  there is only ever the ciphertext. *Create a backup* saves there under the offered name, numbered ("… (1).velvet") rather
  than over a file of that name, and the page names the folder; *Restore from a backup* lists every file there, the one
  written last first, with its name and when it was written, and asks for the chosen one's passphrase; an empty folder
  says where to copy a `.velvet` file and offers Look again. A file there is a `file://` document, read and written by
  the same calls as a content URI, so saving and restoring stay one path through `BackupRepository`. A device with no
  picker and no shared storage keeps to the picker, whose absence the page says.
- **The TV** has the Backup page (Settings' look: the words at the left, the two rows on a card, dialogs for the
  passphrase and the folder), the last row of Settings' About, and Setup's *Restore from a backup* under Add on the
  first run. The passphrase is typed in `TvPassphraseField` (dots, a password keyboard, *Show the passphrase* beside the
  action) and lives only in its field and the `CharArray` handed down, as on the phone.

## Consequences
- The switch to the release key is one uninstall, done by the owner with a backup in hand (`docs/release.md`). After
  it, a debug-signed build can no longer be installed over `codes.afk.velvet`: agents test on
  `codes.afk.velvet.profile`, or on debug builds given an `applicationIdSuffix` of `.debug` (a follow-up once the phone
  runs the release, not before: today's phone still runs the debug-signed app).
- Losing the keystore means no update can ever be installed over the release again; the owner keeps a copy somewhere
  safe. Losing a backup's passphrase loses that backup; the page says so.
- The shared sheet stands on the keyboard (`SheetHost` pads for the IME), which any later sheet with a field gets too.
- A new part of the device's state that the viewer would miss after a reinstall is a new field in the payload, and
  `BackupPayloadTest`'s every-part round trip is the place to add it.
