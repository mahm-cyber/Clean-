# GitHub Release Build Setup (PulseClean)

This repository includes a GitHub Actions workflow (`.github/workflows/release.yml`) that automatically builds both a signed **Release APK** (`app-release.apk`) and **Android App Bundle** (`app-release.aab`) whenever you:

- Push to `main` or `master` (uploads APK & AAB under the workflow run's **Artifacts** section)
- Push a version tag like `v1.0.0` (automatically creates a **GitHub Release** with both files attached)
- Click **Run workflow** manually in the GitHub **Actions** tab

---

## Configure Your Production Signing Key (Recommended)

Before publishing to Google Play or installing updates over previous versions, configure a persistent upload keystore in GitHub Secrets. (If you haven't added these secrets yet, the workflow still succeeds using a temporary signing key so you can test right away.)

### 1. Generate your upload keystore locally

> The key alias **must** be `upload` to match `app/build.gradle.kts`.

```bash
keytool -genkeypair -v \
  -keystore my-upload-key.jks \
  -storetype PKCS12 \
  -alias upload \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Keep `my-upload-key.jks` stored safely offline—it is excluded by `.gitignore` and should never be committed to Git.

### 2. Encode the keystore to Base64

- **macOS / Linux:**
  ```bash
  base64 -i my-upload-key.jks | tr -d '\n'
  ```
- **Windows (PowerShell):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks"))
  ```

### 3. Add GitHub Repository Secrets

In your GitHub repository, open **Settings → Secrets and variables → Actions → New repository secret** and add these 3 secrets:

| Secret Name | Value |
| --- | --- |
| `KEYSTORE_BASE64` | The single-line Base64 output from Step 2 |
| `STORE_PASSWORD` | The keystore password you chose in Step 1 |
| `KEY_PASSWORD` | The key password you chose in Step 1 |

### 4. Publish a GitHub Release

```bash
git tag v1.0.0
git push origin v1.0.0
```
