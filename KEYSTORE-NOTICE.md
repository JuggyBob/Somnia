# Release signing — where the key lives

The Somnia upload keystore and its password are **not** in this project
tree (by design, so they can never be committed or zipped by accident).

Sandbox storage (moved here 2026-12-31, contents never read or echoed
during setup):

- Keystore: `/root/.config/somnia-secrets/my-upload-key.jks` (mode 600)
- Password file: `/root/.config/somnia-secrets/release-password.txt` (mode 600)
- Directory permissions: 700

## Building a signed release

```bash
./build-release.sh            # release APK + AAB, secrets injected via env
```

`build-release.sh` sets `KEYSTORE_PATH`, `STORE_PASSWORD` and
`KEY_PASSWORD` (alias `upload`, per `app/build.gradle.kts`) from those
files and runs `:app:assembleRelease` + `:app:bundleRelease`.
It prints no secret values.

On a personal machine, equivalent manual setup: copy the keystore
anywhere outside the repo, then set the three env vars above before
running Gradle, or place `my-upload-key.jks` at the project root
(the signing config's default path) — never commit it (`*.jks` is
already gitignored).

**Never publish these files** — no git, no GitHub secrets without an
explicit decision, no chat pastes. Same handling as passwords: file
drop into the sandbox only, shred/move-on-revocation when rotating.
