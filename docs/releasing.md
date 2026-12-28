# Releasing

`.github/workflows/release.yml` builds, tests and signs the APK on GitHub, then creates a **draft** release.

## One-time setup

### 1. Create the protected environment

On GitHub: **Settings → Environments → New environment**, named `release`. Then:

- Turn on **Required reviewers** and add yourself. Leave **Prevent self-review** off.
- Under **Deployment branches and tags**, choose **Selected branches and tags** and add `main`.
- Click **Save protection rules**.

Do this before the workflow first runs, so the key is never stored without these rules.

### 2. Upload the signing key

Needs the [GitHub CLI](https://cli.github.com), signed in (`gh auth login`). In PowerShell, from the
SleepWell folder that has your `keystore.properties`:

```powershell
$p = @{}
Get-Content keystore.properties | Where-Object { $_ -match '^\s*[^#!\s]' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    $p[$name.Trim()] = $value.TrimStart() -replace '\\(.)', '$1'
}
$store = $p.storeFile
if (-not [IO.Path]::IsPathRooted($store)) { $store = Join-Path app $store }
$encoded = [Convert]::ToBase64String([IO.File]::ReadAllBytes((Resolve-Path $store)))
$repo = 'well-noted/SleepWell'
gh secret set KEYSTORE_BASE64 --env release --repo $repo --body $encoded
gh secret set STORE_PASSWORD --env release --repo $repo --body $p.storePassword
gh secret set KEY_ALIAS --env release --repo $repo --body $p.keyAlias
gh secret set KEY_PASSWORD --env release --repo $repo --body $p.keyPassword
```

Keep your own backup of the keystore. GitHub won't let you download a secret again.

## Each release

1. Raise `versionName` and `versionCode` in `app/build.gradle.kts` and merge to `main`.
2. In **Actions → Release APK**, review the waiting run and approve it.
3. Download `SleepWell.apk` from the draft under **Releases**, install it and try it.
4. Publish the draft. The download link and the in-app updater pick it up from then.

Before approving, check that any change to the workflow since the last release is one you meant to make.
