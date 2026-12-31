# Repository postmortem and cleanup — 31 December 2026

## Executive result

The v2.2.0 release itself contains the expected current inventory. The visible repository catalogue was stale because the generated JSON was placed in the CI artifact but was not written back to the repository. The mismatch was a publication-metadata workflow defect, not evidence that the v2.2.0 `.mpp` omitted the latest source patches.

The cleanup keeps Kotlin source and compiled bundles separate, groups release history and legacy recovery packages into clearly named folders, and makes catalogue synchronization automatic.

## Evidence checked

The exact successful **Build patches bundle** artifact was downloaded and inspected:

- Workflow run: [#52837063136](https://github.com/zahid450/zee-morphe-patches/actions/runs/52837063136)
- Source commit: [`c745e9e`](https://github.com/zahid450/zee-morphe-patches/commit/c745e9e424b655db7249a30dd9109e29e0468c2f)
- Generated catalogue: version 2.2.0, **262 patches**, **172 default ON**, **90 default OFF**, **34 universal (all OFF)**, **65 app labels** and **61 Android package IDs**.
- The main branch was six commits ahead of that build. Comparing the two commits showed only README, CHANGELOG, the v2.2.0 bundle/provenance/checksum and Morphe source metadata changes; no Kotlin patch-source files changed after the v2.2.0 build.

Before this cleanup, the tracked root `patches-list.json` still identified itself as v2.1.9 and contained 261 entries (172 ON / 89 OFF). The root catalogue therefore disagreed with the v2.2.0 release artifact and with the v2.2.0 release documentation.

## Root cause

1. `PatchListGenerator.kt` generated `patches-list.json` during the build.
2. `build.yml` included the generated JSON beside the `.mpp` in the uploaded CI artifact.
3. `release.yml` extracted the JSON to validate the release inventory, but only committed the `.mpp`, provenance JSON and checksum.
4. No main-branch build step committed the generated catalogue back to the repository.

As a result, the release was correct but the browsable source catalogue was not refreshed. The old generator note also explicitly said the release workflow did not update the metadata, which reinforced the gap.

## Changes in this cleanup branch

### Catalogue synchronization

- Main-branch CI now commits the generated `patches-list.json` only when it changes.
- The write-back step is restricted to pushes on `main`; pull requests and fork builds do not write to the repository.
- Release publishing takes the catalogue from the exact same CI artifact as the `.mpp`, checks its version and inventory, and commits it with the release files.
- The release workflow also regenerates `patches-bundle.json` version, download URL and inventory summary from that verified artifact.
- The generator's note and the release guide now describe the actual synchronization process.

When the branch is merged, the first main build refreshes the stale root catalogue. The build job's `GITHUB_TOKEN` push does not itself trigger another workflow run, so the matching `workflow_run` release job explicitly accepts a `main` advance only when the sole changed path is `patches-list.json`, then fast-forwards to that metadata commit and continues with the original verified artifact. Any source, workflow or documentation change makes the build stale and causes it to be skipped. Because v2.2.0 already exists, this catalogue refresh does not create or replace a release.

### Follow-up workflow hardening

The follow-up review identified that the catalogue write-back originally ran before the .mpp bundle had passed its structural gate and been uploaded. It now runs only after the verified bundle artifact upload succeeds.

- Builds for the same Git ref are serialized. A newer pending main build supersedes an older pending snapshot; running builds still use a non-force push. Main-branch pushes and manual main-branch builds both sync the catalogue, while PR, dev and tag builds do not.
- The Gradle/build job has read-only repository permission. A separate sync-catalogue job receives contents-write permission only after the build job succeeds and the artifact is uploaded. It downloads and validates the exact catalogue from that artifact; the PR build process never receives a write-capable repository token.
- Before synchronizing, the sync job compares the triggering commit with the latest origin/main. It only accepts a catalogue-only advance. If source, workflow or documentation files advanced, the older build skips synchronization so a newer main build can publish the correct snapshot.
- If a concurrent build has already pushed the exact same catalogue, the losing push verifies that the remote catalogue is byte-identical and exits successfully. It never force-pushes over main.
- A shared Python validator runs before bundle creation and again against the exact release artifact. It checks catalogue version, non-empty patch inventory, patch names, boolean defaults, compatibility metadata and package IDs. It explicitly rejects any universal patch whose default is ON; null and empty compatibility arrays are both treated as universal.
- The regression workflow now runs unit tests for the validator, including positive inventory counts, universal-default rejection, malformed defaults, version mismatch, missing package IDs and manifest consistency.
- Release metadata is regenerated through the same tested validator. The Morphe manifest's version, download URL and inventory description are checked; provenance now records default ON/OFF counts, universal count, app-label/package-ID coverage and the generated catalogue SHA-256 alongside the bundle and artifact hashes.
- The release push is non-force. If main advances while release metadata is being committed, publishing stops before creating the release tag so the latest build can be reviewed and retried safely.

These controls improve build/release integrity. They do not replace list-patches, patch-time tests against stock APKs or device runtime testing.

### Clear bundle organization

The archive is organized as:

```text
bundles/
├── releases/
│   ├── patches-1.1.0.mpp
│   ├── patches-1.2.0.mpp
│   ├── patches-1.2.1.mpp
│   ├── patches-2.1.9.mpp
│   ├── patches-2.1.9.provenance.json
│   ├── patches-2.2.0.mpp
│   ├── patches-2.2.0.mpp.sha256
│   └── patches-2.2.0.provenance.json
└── legacy/
    └── per-app/
        ├── Zee-ADM-1.0.2.mpp
        ├── Zee-ARY-PLUS-1.0.1.mpp
        ├── Zee-Beeper-1.1.1.mpp
        ├── Zee-Brave-2.0.7.mpp
        ├── Zee-Brave-Selection-2.0.7-ExternalDownloader.json
        ├── Zee-IDM-1.0.3.mpp
        ├── Zee-Video-Downloader-1.1.1.mpp
        └── Zee-Vivaldi-1.1.1.mpp
```

`patches/` remains the Kotlin source project. `bundles/releases/` contains integrated build outputs. `bundles/legacy/per-app/` holds archived per-app recovery snapshots. The two main folders should not be merged: they represent source and compiled artifacts, not duplicate versions of the same files. No historical bundle is deleted.

### Description and documentation

- README now describes the broader supported app categories and documents the source/catalogue/release distinction.
- CHANGELOG and release instructions use the new release archive path.
- The Morphe Gradle patch-source description no longer describes the project as a premium-unlock collection; it now reflects browsing, downloading, media, messaging, utility and productivity patches.

## Not changed

- No Kotlin patch implementation, compatibility fingerprint, target version, default, hook or option was changed by this cleanup.
- No premium-like patch definitions were audited or modified.
- No release tag was created, no published GitHub release asset was replaced, and no existing bundle was deleted.
- The old professional audit remains a dated historical record; this postmortem records the later v2.2.0 findings and cleanup.

## Remaining manual GitHub setting

The connected GitHub actions available for this session can edit repository files and branches, but do not expose a write operation for the repository **About** description or topics. The GitHub About panel therefore still needs a one-time manual update in repository settings.

Suggested About description:

> Independent Morphe source for Android browser, downloader, media, messaging, utility and productivity app patches. Version-specific compatibility; see the README and Releases for current inventory and testing status.

Suggested topics: `android`, `morphe`, `morphe-patches`, `kotlin`, `android-customization`, `app-patching`, `privacy`.

## Review gate

This branch is intended for review and CI validation. It does not merge itself into `main`. Review the resulting PR and green workflow checks before merging.


## Follow-up security review — release workflow boundary (31 December 2026)

PR #20 was merged to `main` by the repository owner at merge commit `d24ae0b621e22907017e02e8497ff1cd8dae8d6f`. Its PR-head Build patches bundle and Regression tests workflows both completed successfully. The subsequent main-branch build was still running when this follow-up review began.

PR #21, `security: harden release workflow source validation`, was merged to `main` at `651956df8a148f17df230d9d44306ce592636dd3` on 31 December 2026. Its release-source validation and job-scoped permissions are active on `main`.

### Release-source validation changes merged in PR #21

- Workflow-level permissions are reduced to `actions: read` and `contents: read`; only the `release` job requests `contents: write`.
- The job condition accepts automatic runs only from a successful `main` build whose head repository is this repository. Manual release dispatch is accepted only from the `main` ref.
- A new `scripts/validate_release_run.py` checks the GitHub API metadata for the selected run and configured build workflow: workflow ID, name, path and active state; allowed event (`push` or `workflow_dispatch`); completed-success status; `main` branch; exact source SHA; and both repository identities.
- The run ID is validated as numeric before it is used in an API path.
- Artifact selection requires exactly one unexpired `zee-morphe-patches-mpp` artifact rather than silently selecting the first match. The API-provided SHA-256 must be present, well-formed and equal the downloaded artifact hash; missing or mismatched digests fail closed.
- Unit tests cover accepted push/manual runs and rejection of pull-request runs, fork sources, wrong workflow identity/path, inactive workflows, unsuccessful or incomplete runs, wrong branch/SHA/repository, invalid metadata and missing/malformed/mismatched artifact digests.
- Release instructions document the validation boundary and job-scoped permissions.

### Remaining repository-level control

The GitHub branch endpoint reported that `main` is not protected and has no required status checks configured. This follow-up does not attempt to change repository administration settings. After the workflow PR is reviewed, configure a repository ruleset or branch protection requiring pull requests and the relevant CI checks, while blocking force pushes and branch deletion. Confirm the exact required check names from actual workflow runs before enabling them.

### PR #21 verification and scope

PR #21's latest commit completed both Build patches bundle and Regression tests successfully before merge. The release-workflow validation is active on `main`. It did not modify Kotlin patch sources, compatibility fingerprints, defaults, the v2.2.0 bundle, release tags or published assets. No release was created or replaced.


## Workflow dependency pinning and visual presentation review — 31 December 2026

### Immutable GitHub Actions references

The action-pin follow-up branch `security/release-workflow-boundary` pins every external Marketplace action reference in all three workflows to a full 40-character commit SHA. These pin changes are separate from merged PR #21 and are not yet active on `main`. The selected upstream release tags were checked against GitHub's tag refs, and each resolved commit reports a valid GitHub signature:

| Action | Release | Commit SHA |
|---|---|---|
| `actions/checkout` | v7.0.1 | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| `actions/setup-java` | v6.3.0 | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
| `actions/setup-node` | v7.2.0 | `8fccf151e3ba8038c300f83b40c8fd1e94f9c5ce` |
| `actions/upload-artifact` | v7.0.2 | `cf430e030ddbb5b0abf93d22962f4752f3646cd9` |
| `actions/download-artifact` | v8.0.2 | `9000827ccba6bdab643e8b6fd33ac0654aef8333` |

A new regression test, `tests/test_workflow_action_pins.py`, scans all workflow files and rejects external action references without an immutable SHA and human-readable release label. Because setup-java v6.3.0 makes compiler annotations opt-in, `problem-matcher: true` is explicit to preserve build diagnostics.

### Visual redesign status

The visual redesign is already implemented on `main`; this review found no missing core deliverable that warrants replacing it. `README.md` uses `assets/banner.svg` as its full-width project banner and a prominent linked `assets/add-to-morphe.svg` call-to-action. It also has release/build/license/star badges, compact section navigation, a release summary, compatibility/verification tables, app inventory, quick-start guidance and repository-layout documentation. The CTA links to the Morphe source-add flow. No visual asset or published README change is needed in this follow-up.

### Scope

These additions are workflow supply-chain and documentation hardening only. No Kotlin patch source, compatibility fingerprint, target version, default, hook, v2.2.0 bundle, release tag or published release asset is modified.


### Dependency update automation

A Dependabot configuration is included in the action-pin follow-up to propose weekly updates for GitHub Actions and Gradle dependencies. Its update PRs remain subject to the repository's normal CI and human review; Dependabot does not publish releases or merge updates automatically.

### Main branch protection still requires owner settings

At the latest repository review, GitHub reported that the `main` branch had no branch protection or required status checks configured. The connected GitHub integration can read this setting but does not expose the repository-administration write permission needed to change it. The repository owner should enable a ruleset requiring pull requests, require the Build patches bundle and Regression tests checks, and block force pushes and branch deletion. Confirm the exact check names on the current PR before selecting them in Settings.


The repository-admin handoff is documented in [`docs/REPOSITORY-ADMIN-SETUP.md`](../REPOSITORY-ADMIN-SETUP.md). It records the observed unprotected-main state and the recommended active ruleset, required CI checks, force-push/deletion restrictions, bypass policy and Dependabot security settings. The owner must apply these settings manually because this connection does not have repository-administration write access.
