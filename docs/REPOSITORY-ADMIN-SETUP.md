# Repository administrator setup

This is a one-time GitHub Settings task for the owner of `zahid450/zee-morphe-patches`. It complements workflow-level permissions and CI validation; it does not change patch source or release contents.

## Observed state

The GitHub branch endpoint reported `main` as unprotected with no required status checks configured during the 31 December 2026 review. The connected GitHub integration can inspect this state but does not have the repository-administration permission required to create or edit branch rulesets.

## Recommended `main` ruleset

In the repository, open **Settings → Rules → Rulesets → New branch ruleset**.

1. Name it `Protect main`.
2. Target the `main` branch.
3. Set enforcement to **Active**.
4. Require a pull request before merging. For a single-maintainer workflow, keep the required approval count at zero unless another reviewer is available; CI must still be green.
5. Require these status checks, using the exact check names shown in the current PR checks:
   - `Build .mpp`
   - `Regression fixtures`
6. Block force pushes and branch deletion.
7. Do not require the branch to be strictly up to date unless merge queue or regular update merges are part of the maintenance process; strict up-to-date rules can create avoidable CI reruns.
8. Keep bypass access limited to the repository owner/admin for documented emergency recovery. Do not grant bypass to ordinary contributors or automation.

Before saving, confirm the check names in the ruleset selector against the current PR check list. GitHub may display workflow job names rather than workflow display names.

## Actions and dependency settings

- Keep repository default workflow token permissions read-only where possible. Workflow YAML should grant write permission only to the specific job that needs it.
- Keep the **Allow GitHub Actions to create and approve pull requests** setting disabled unless a reviewed workflow specifically needs it. Dependabot does not require that setting to open its normal dependency PRs.
- Under **Settings → Code security and analysis**, enable Dependabot alerts and Dependabot security updates where available.
- The repository now includes `.github/dependabot.yml` for weekly GitHub Actions and Gradle version-update PRs. Review those PRs normally; do not enable automatic merging for patch-source or release-workflow dependencies.
- Gradle dependency verification is active through `gradle/verification-metadata.xml`. See [DEPENDENCY-VERIFICATION.md](DEPENDENCY-VERIFICATION.md) for the baseline's integrity limits and the reviewed update procedure.

## Code scanning

The `CodeQL` workflow analyzes the Java/Kotlin patch sources and GitHub Actions workflow files. It runs for pull requests targeting `main`, pushes to `main`, and weekly on a schedule. The Java/Kotlin job compiles the patch sources using the repository's established Gradle task before analysis. Results are published to the repository's Code scanning tab when GitHub accepts the analysis upload.

The workflow's check names are `Analyze Java and Kotlin` and `Analyze GitHub Actions`. Consider adding them to the `main` ruleset only after successful runs on `main` and after confirming the exact names shown in GitHub's required-check selector. Keep the existing build and regression checks mandatory; CodeQL is an additional security signal, not a replacement for build validation or runtime testing.

## Recovery notes

If a required check is renamed, update the ruleset to the new verified check name before merging. For a failed release or catalogue sync, use the release guide's matching successful main build run ID; do not bypass the source-run or artifact-digest validation. Any emergency bypass should be recorded in an issue or audit note with the reason and resulting commit.
