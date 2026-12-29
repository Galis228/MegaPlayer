"""Ensure edits to repository checks and their tooling inputs trigger verification."""

from pathlib import Path
import unittest

WORKFLOW = Path(__file__).resolve().parents[1] / 'workflows/ci.yml'


class RepositoryChecksTest(unittest.TestCase):
    def test_packaging_entry_points_are_manual_only(self):
        for name in ('build-android.yml', 'build-ios.yml', 'verify-repository-checks.yml'):
            workflow = (WORKFLOW.parent / name).read_text()
            events = workflow.split('on:\n', 1)[1].split('\nconcurrency:', 1)[0]
            self.assertIn('  workflow_dispatch:', events)
            self.assertNotRegex(events, r'(?m)^  (push|pull_request):')
            self.assertNotIn('uses: ./.github/actions/ci-changes', workflow)
        self.assertIn('python3 scripts/check_translation_mechanics.py', WORKFLOW.read_text())

if __name__ == '__main__':
    unittest.main()
