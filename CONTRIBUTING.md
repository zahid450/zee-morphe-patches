# Contributing

Thank you for helping improve Zee Morphe Patches. Reports and technically grounded patch proposals are welcome.

## Before opening an issue

- Search existing issues for the same app, version, and behaviour.
- Confirm the exact app version and architecture.
- Use a clean, unmodified stock app build when testing.
- Reproduce the issue with a minimal patch selection where possible.
- Do not share APKs, private account data, authentication tokens, or personal information.

## Bug reports

Use the **Bug report** issue template. Include the app version, Android version, device architecture, Morphe Manager version, bundle version, selected patches, reproduction steps, and relevant logs.

A report that says only "it doesn't work" is difficult to investigate. Please include enough detail to reproduce the problem.

## Patch requests

Use the **Patch request** template. Explain the current behaviour, desired behaviour, target app version, and why the change is useful.

Requests that depend on server-side validation, remote entitlements, or account permissions may not be achievable through an APK patch.

## Pull requests

- Keep changes focused and explain the problem they solve.
- Preserve existing patch compatibility checks and version fingerprints unless there is evidence they must change.
- Do not weaken signature, licensing, entitlement, DRM, certificate-trust, or other security-related checks as an incidental change.
- Document new options and state whether they are enabled by default.
- Include build/test evidence and clearly distinguish static or patch-time checks from Android runtime testing.
- Preserve upstream attribution and license notices for reused code or binaries.
- Do not commit generated release artifacts or manually edit generated patch metadata unless the release workflow requires it.

## Verification expectations

At minimum, run the relevant Gradle task and report its result. For patch changes, include the target app build and the exact patch selection used. Runtime claims should be supported by an actual device or emulator test; a successful build alone is not runtime verification.

## Code of conduct

Be respectful, constructive, and focused on the technical work. Harassment, personal attacks, and discriminatory behaviour are not acceptable.
