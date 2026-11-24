# Release builds

How Velvet's release is signed, and how the owner's phone moves from the debug-signed app to it (ADR 0017). The steps
marked **owner** are the owner's alone: no agent makes, reads or prints the keystore or its passwords, and no agent
uninstalls `codes.afk.velvet`.

## 1. Make the release key (owner, once)

Run these in your own terminal (or as `! <command>` in a Claude session, so the passwords are typed into keytool, never
into the chat). keytool asks for the keystore's password twice; a PKCS12 keystore has one password, which is also the
key's.

```sh
mkdir -p ~/.velvet && chmod 700 ~/.velvet
keytool -genkeypair -v \
  -keystore ~/.velvet/release.jks -storetype PKCS12 \
  -alias velvet -keyalg RSA -keysize 4096 -validity 36525 \
  -dname "CN=Velvet"
chmod 600 ~/.velvet/release.jks
```

(`-validity 36525` is 100 years in days. If `keytool` is not on the path: `"$(/usr/libexec/java_home -v 17)/bin/keytool"`.)

Then put the four properties in `~/.gradle/gradle.properties`, outside the repository (never in `local.properties`),
and make that file yours alone:

```properties
VELVET_RELEASE_STORE_FILE=~/.velvet/release.jks
VELVET_RELEASE_STORE_PASSWORD=<the keystore's password>
VELVET_RELEASE_KEY_ALIAS=velvet
VELVET_RELEASE_KEY_PASSWORD=<the same password>
```

```sh
chmod 600 ~/.gradle/gradle.properties
```

Environment variables of the same names work too (CI, a one-off build). The build expands a leading `~/`.

**Back the keystore up now**, with its password, somewhere safe and off this Mac (a password manager that holds files,
an encrypted drive). It cannot be made again: without it no update can ever be installed over the release, and the
only way forward is another uninstall that wipes Velvet's data.

## 2. Build the release

```sh
./gradlew :app:assembleRelease --max-workers=4
```

The APK is `app/build/outputs/apk/release/app-release.apk`. Check that it is signed with the release key (this prints
the certificate's digests, nothing secret):

```sh
"$ANDROID_HOME"/build-tools/*/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

Without the four properties the same command builds `app-release-unsigned.apk` and says, in one line, how to sign it;
`check` and CI never need them. With some but not all of them set, the build stops and names the missing ones.

The release is R8-shrunk and optimised exactly as the `profile` variant measured it (`profile` is `initWith(release)`),
without the profile's own package, `profileable` flag and loopback HTTP.

## 3. Move the phone from the debug-signed app to the release (owner)

The phone's `codes.afk.velvet` is signed with the debug key, and Android installs an update only with the same key. So
the switch takes one uninstall, and an uninstall wipes the add-ons' links, the settings, My List and progress. Back up
first.

0. Make sure the phone runs a build with Backup (Settings, at the foot: About → Backup). An agent installs it over the
   app with `adb install -r` (same key, nothing lost).
1. **Back up.** In Velvet: Settings → Backup → Create a backup. Pick a passphrase of at least 10 characters (keep it in
   your password manager), Save backup, and save the file in Downloads. The page then shows the backup with its date
   and how many add-ons it holds.
2. **Copy the file off the phone**, by Drive (Files → Downloads → share to Drive) or USB:
   `adb pull /sdcard/Download/velvet-backup-<date>.velvet ~/`.
3. **Uninstall Velvet** (owner, your explicit OK): long-press its icon → Uninstall, or
   `adb uninstall codes.afk.velvet`. Leave `codes.afk.velvet.profile` alone; it is the agents' test copy.
4. **Install the release:** `adb install app/build/outputs/apk/release/app-release.apk`.
5. **Restore.** Velvet opens on Setup with no add-on yet, and Settings opens only from Home: add any add-on to get
   there (Cinemeta's link, `https://v3-cinemeta.strem.io/manifest.json`, works), Continue, then Settings → Backup →
   Restore from a backup. Choose the `.velvet` file, type its passphrase and Restore. Velvet replaces what it has (that
   first add-on included) with the backup and goes home with your add-ons; their catalogs fill in as each answers.

A wrong passphrase, a damaged file or a backup from a newer Velvet changes nothing and says so in one sentence.

## 4. After the switch

- A debug build can no longer be installed over `codes.afk.velvet` (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`), and must not
  be: an agent never uninstalls it. Agents test on `codes.afk.velvet.profile` (`tools/profile-measure.sh`), which they
  may wipe and reinstall freely.
- **Follow-up, not done yet:** give debug builds `applicationIdSuffix = ".debug"` and their own label, so a debug build
  installs beside the release as the profile build does. It waits for the switch, because until then the phone's app
  is the debug-signed `codes.afk.velvet` and a suffix would orphan its data.
- Every later release is built and installed the same way (`adb install -r`), with the same key: nothing is lost.
