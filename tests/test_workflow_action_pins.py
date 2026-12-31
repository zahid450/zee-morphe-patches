import re
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
WORKFLOWS = ROOT / ".github" / "workflows"
USES_LINE = re.compile(r"^\s*uses:\s*([^\s#]+)(?:\s+#\s*(v[^\s]+))?\s*$")
COMMIT_SHA = re.compile(r"^[0-9a-f]{40}$")


class WorkflowActionPinTests(unittest.TestCase):
    def test_every_marketplace_action_uses_an_immutable_commit_sha(self):
        workflow_files = sorted(WORKFLOWS.glob("*.yml"))
        self.assertTrue(workflow_files, "No GitHub Actions workflow files were found.")

        checked = 0
        problems = []
        for workflow in workflow_files:
            for line_number, line in enumerate(
                workflow.read_text(encoding="utf-8").splitlines(), start=1
            ):
                if not re.match(r"^\s*uses:", line):
                    continue

                match = USES_LINE.match(line)
                if not match:
                    problems.append(
                        f"{workflow.relative_to(ROOT)}:{line_number}: malformed uses line"
                    )
                    continue

                action_ref, version_label = match.groups()
                if action_ref.startswith("./") or action_ref.startswith("docker://"):
                    continue

                if "@" not in action_ref:
                    problems.append(
                        f"{workflow.relative_to(ROOT)}:{line_number}: {action_ref} has no ref"
                    )
                    continue

                action, ref = action_ref.rsplit("@", 1)
                checked += 1
                if not COMMIT_SHA.fullmatch(ref):
                    problems.append(
                        f"{workflow.relative_to(ROOT)}:{line_number}: "
                        f"{action} must use a full 40-character commit SHA"
                    )
                if not version_label or not re.fullmatch(r"v[0-9][0-9A-Za-z.+-]*", version_label):
                    problems.append(
                        f"{workflow.relative_to(ROOT)}:{line_number}: "
                        "add a readable version comment such as '# v7.0.1'"
                    )

        self.assertGreater(checked, 0, "No external GitHub Actions references were checked.")
        self.assertEqual(problems, [], "\n".join(problems))


if __name__ == "__main__":
    unittest.main()
