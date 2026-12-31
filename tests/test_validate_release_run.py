import unittest

from scripts.validate_release_run import validate_artifact_digest, validate_release_run


def valid_metadata(event="push"):
    workflow = {
        "id": 12345,
        "name": "Build patches bundle",
        "path": ".github/workflows/build.yml",
        "state": "active",
    }
    run = {
        "id": 98765,
        "workflow_id": 12345,
        "name": "Build patches bundle",
        "event": event,
        "status": "completed",
        "conclusion": "success",
        "head_branch": "main",
        "head_sha": "a" * 40,
        "repository": {"full_name": "owner/repo"},
        "head_repository": {"full_name": "owner/repo"},
    }
    return run, workflow


class ReleaseRunValidationTests(unittest.TestCase):
    def assert_valid(self, event="push"):
        run, workflow = valid_metadata(event)
        result = validate_release_run(
            run,
            workflow,
            repository="owner/repo",
            head_sha="a" * 40,
            head_branch="main",
        )
        self.assertEqual(result["run_id"], "98765")
        self.assertEqual(result["workflow_id"], 12345)
        self.assertEqual(result["event"], event)

    def test_accepts_successful_first_party_main_push(self):
        self.assert_valid("push")

    def test_accepts_successful_manual_main_build(self):
        self.assert_valid("workflow_dispatch")

    def test_rejects_pull_request_build(self):
        run, workflow = valid_metadata("pull_request")
        with self.assertRaisesRegex(ValueError, "not allowed"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_different_workflow_id(self):
        run, workflow = valid_metadata()
        run["workflow_id"] = 999
        with self.assertRaisesRegex(ValueError, "trusted build workflow"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_untrusted_workflow_path(self):
        run, workflow = valid_metadata()
        workflow["path"] = ".github/workflows/other.yml"
        with self.assertRaisesRegex(ValueError, "path is not trusted"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_inactive_workflow(self):
        run, workflow = valid_metadata()
        workflow["state"] = "disabled_manually"
        with self.assertRaisesRegex(ValueError, "not active"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_unsuccessful_or_incomplete_run(self):
        for status, conclusion in (
            ("in_progress", None),
            ("completed", "failure"),
            ("completed", "cancelled"),
        ):
            with self.subTest(status=status, conclusion=conclusion):
                run, workflow = valid_metadata()
                run["status"] = status
                run["conclusion"] = conclusion
                with self.assertRaisesRegex(ValueError, "not completed successfully"):
                    validate_release_run(
                        run, workflow, repository="owner/repo",
                        head_sha="a" * 40, head_branch="main",
                    )

    def test_rejects_wrong_branch(self):
        run, workflow = valid_metadata()
        run["head_branch"] = "dev"
        with self.assertRaisesRegex(ValueError, "main branch"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="dev",
            )

    def test_rejects_wrong_commit(self):
        run, workflow = valid_metadata()
        with self.assertRaisesRegex(ValueError, "SHA does not match"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="b" * 40, head_branch="main",
            )

    def test_rejects_wrong_repository(self):
        run, workflow = valid_metadata()
        run["repository"]["full_name"] = "attacker/fork"
        with self.assertRaisesRegex(ValueError, "run repository"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_fork_head_repository(self):
        run, workflow = valid_metadata()
        run["head_repository"]["full_name"] = "contributor/fork"
        with self.assertRaisesRegex(ValueError, "first-party"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_missing_or_invalid_workflow_id(self):
        run, workflow = valid_metadata()
        workflow["id"] = True
        with self.assertRaisesRegex(ValueError, "valid numeric ID"):
            validate_release_run(
                run, workflow, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )

    def test_rejects_non_object_metadata(self):
        with self.assertRaisesRegex(ValueError, "JSON objects"):
            validate_release_run(
                [], {}, repository="owner/repo",
                head_sha="a" * 40, head_branch="main",
            )


    def test_accepts_matching_artifact_digest(self):
        digest = "c" * 64
        self.assertEqual(validate_artifact_digest(digest, digest), digest)

    def test_rejects_missing_artifact_digest(self):
        with self.assertRaisesRegex(ValueError, "Artifact metadata"):
            validate_artifact_digest("", "c" * 64)

    def test_rejects_malformed_artifact_digest(self):
        with self.assertRaisesRegex(ValueError, "valid lowercase SHA-256"):
            validate_artifact_digest("z" * 64, "c" * 64)

    def test_rejects_artifact_digest_mismatch(self):
        with self.assertRaisesRegex(ValueError, "does not match"):
            validate_artifact_digest("c" * 64, "d" * 64)


if __name__ == "__main__":
    unittest.main()
