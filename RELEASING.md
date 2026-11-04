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

## Bundled libraries

Three Swing libraries are not on Maven Central and are committed under `libs/` in standard
repository layout, declared in the pom as a `file://${project.basedir}/libs` repository:

| Artifact | Why |
|---|---|
| `org.jdesktop:timingframework:1.0` | not published to Central |
| `raven.toast:swing-toast-notifications:1.0.4` | not published to Central |
| `raven.swing:spinner-progress:1.0.0` | not published to Central |

They were previously installed by hand into a developer's `~/.m2`, which is why the build passed
locally and failed on every clean machine and CI runner. Keeping them in `libs/` means a fresh clone
and a runner resolve them with no manual step.

To upgrade one, drop the new jar and pom into its `libs/<group>/<artifact>/<version>/` directory and
update the version in `pom.xml`; delete the old directory in the same commit.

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
