#!/usr/bin/env python3
"""Validate that a release is consuming a trusted, successful main-branch build."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any

EXPECTED_BUILD_WORKFLOW_NAME = "Build patches bundle"
EXPECTED_BUILD_WORKFLOW_PATH = ".github/workflows/build.yml"
ALLOWED_BUILD_EVENTS = {"push", "workflow_dispatch"}


def validate_release_run(
    run: dict[str, Any],
    workflow: dict[str, Any],
    *,
    repository: str,
    head_sha: str,
    head_branch: str,
) -> dict[str, str | int]:
    """Reject runs that are not the exact successful first-party main build."""
    if not isinstance(run, dict) or not isinstance(workflow, dict):
        raise ValueError("Build run and workflow metadata must be JSON objects.")

    if workflow.get("name") != EXPECTED_BUILD_WORKFLOW_NAME:
        raise ValueError("The configured build workflow has an unexpected name.")
    if workflow.get("path") != EXPECTED_BUILD_WORKFLOW_PATH:
        raise ValueError("The configured build workflow path is not trusted.")
    if workflow.get("state") != "active":
        raise ValueError("The configured build workflow is not active.")

    workflow_id = workflow.get("id")
    if not isinstance(workflow_id, int) or isinstance(workflow_id, bool):
        raise ValueError("The configured build workflow has no valid numeric ID.")
    if run.get("workflow_id") != workflow_id:
        raise ValueError("The run was not created by the trusted build workflow.")
    if run.get("name") != EXPECTED_BUILD_WORKFLOW_NAME:
        raise ValueError("The build run has an unexpected display name.")

    event = run.get("event")
    if event not in ALLOWED_BUILD_EVENTS:
        raise ValueError(f"Build event {event!r} is not allowed for releases.")
    if run.get("status") != "completed" or run.get("conclusion") != "success":
        raise ValueError("The selected build run has not completed successfully.")

    if head_branch != "main" or run.get("head_branch") != "main":
        raise ValueError("Releases are restricted to builds from the main branch.")
    if not isinstance(head_sha, str) or not head_sha:
        raise ValueError("Expected source commit SHA is missing.")
    if run.get("head_sha") != head_sha:
        raise ValueError("Build run commit SHA does not match the selected source commit.")

    run_repository = run.get("repository")
    head_repository = run.get("head_repository")
    if not isinstance(run_repository, dict) or run_repository.get("full_name") != repository:
        raise ValueError("Build run repository does not match this repository.")
    if not isinstance(head_repository, dict) or head_repository.get("full_name") != repository:
        raise ValueError("Build source repository is not this first-party repository.")

    return {
        "repository": repository,
        "workflow_id": workflow_id,
        "event": event,
        "head_branch": "main",
        "head_sha": head_sha,
        "run_id": str(run.get("id", "")),
    }



def validate_artifact_digest(expected_digest: str, actual_digest: str) -> str:
    """Require an API-provided SHA-256 digest and match it to downloaded bytes."""
    if not isinstance(expected_digest, str) or not re.fullmatch(r"[0-9a-f]{64}", expected_digest):
        raise ValueError("Artifact metadata must include a valid lowercase SHA-256 digest.")
    if not isinstance(actual_digest, str) or not re.fullmatch(r"[0-9a-f]{64}", actual_digest):
        raise ValueError("Downloaded artifact hash is not a valid lowercase SHA-256 digest.")
    if expected_digest != actual_digest:
        raise ValueError("Downloaded artifact SHA-256 does not match GitHub artifact metadata.")
    return actual_digest


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--run-json", required=True, type=Path)
    parser.add_argument("--workflow-json", required=True, type=Path)
    parser.add_argument("--repository", required=True)
    parser.add_argument("--head-sha", required=True)
    parser.add_argument("--head-branch", required=True)
    args = parser.parse_args()

    try:
        run = json.loads(args.run_json.read_text(encoding="utf-8"))
        workflow = json.loads(args.workflow_json.read_text(encoding="utf-8"))
        summary = validate_release_run(
            run,
            workflow,
            repository=args.repository,
            head_sha=args.head_sha,
            head_branch=args.head_branch,
        )
    except (OSError, json.JSONDecodeError, ValueError) as exc:
        parser.exit(1, f"Release run validation failed: {exc}\n")

    print(
        "Trusted release source verified: "
        f"run #{summary['run_id']} | {summary['event']} | "
        f"{summary['head_branch']}@{summary['head_sha']} | "
        f"workflow ID {summary['workflow_id']}"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
