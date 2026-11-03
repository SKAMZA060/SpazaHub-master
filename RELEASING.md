# Releasing MySpazaPOS

Pushing a commit to `main` (or `master`) builds the Windows and Ubuntu installers on GitHub
runners and publishes them to the download bucket. Nothing is installed or built on the EC2 host.

## What happens on a push

| Trigger | Builds | Uploads to S3 | GitHub Release |
|---|---|---|---|
| push to `main`/`master` | yes | yes (replaces the download) | no |
| push tag `v1.2.0` | yes | yes | yes, as a **draft** |
| manual run, "publish release" off | yes | yes | no |
| manual run, "publish release" on | yes | yes | yes, as a **draft** |

## Bucket keys

Two keys are written per platform:

| Key | Purpose |
|---|---|
| `myspazapos_amd64.deb` / `myspazapos_win64.msi` | what the download page serves; replaced every release |
| `myspazapos_<version>_amd64.deb` / `..._win64.msi` | immutable archive for support |

The unversioned names are the point: a release never requires editing the download page, the
allow-list or a properties file. Bump the version in `pom.xml`; nothing else needs to change.

## Repository secrets

Set these in **Settings → Secrets and variables → Actions**. Without them the build still runs and
the upload step skips with a warning instead of failing.

| Secret | Value |
|---|---|
| `AWS_ACCESS_KEY_ID` | key for a deploy user with `s3:PutObject` on the bucket |
| `AWS_SECRET_ACCESS_KEY` | its secret |
| `AWS_REGION` | `eu-north-1` |
| `AWS_S3_BUCKET` | `elasticbeanstalk-eu-north-1-124355652624` |

Use a dedicated deploy user with write access to that one bucket — not an admin key.

## If a release is wrong

Re-run the workflow from the Actions tab, or push a fix. The upload overwrites the same key, so the
download is corrected on the next green run. To find what shipped before, use the versioned archive
key.
