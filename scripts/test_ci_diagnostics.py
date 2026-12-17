import tempfile
import unittest
from pathlib import Path
from post_ci_diagnostics import output


class DiagnosticsTests(unittest.TestCase):
    def test_utf8_bounded_check_contains_sha_and_failures(self):
        with tempfile.TemporaryDirectory() as directory:
            log = Path(directory) / 'test.log'
            log.write_text('error: actual compiler error\nJUnit XML totals: failures=1\n' + '中' * 100000)
            result = output('compile', 'test-sha', 'failure', [log])
            self.assertEqual('test-sha', result['head_sha'])
            self.assertLessEqual(len(result['output']['summary'].encode()), 58000)
            self.assertIn('actual compiler error', result['output']['summary'])
    def test_successful_native_boundary_markers_are_not_lost_in_large_logs(self):
        with tempfile.TemporaryDirectory() as directory:
            log = Path(directory) / 'native.log'
            log.write_text('ECONOMIC BOUNDARY PASS: real inventory debit\nCANDIDATE BOUNDARY PASS: real registry\n' + 'ordinary log\n' * 10000)
            summary = output('native', 'sha', 'success', [log])['output']['summary']
            self.assertIn('ECONOMIC BOUNDARY PASS:', summary)
            self.assertIn('CANDIDATE BOUNDARY PASS:', summary)

    def test_markdown_fixture_failure_survives_long_report(self):
        with tempfile.TemporaryDirectory() as directory:
            report = Path(directory) / 'acceptance-report.md'
            report.write_text('| sample | prepared scope | FAIL | exact reason |\n' + '| other | scope | SKIP | not run |\n' * 300)
            summary = output('client', 'sha', 'failure', [report])['output']['summary']
            self.assertIn('| sample | prepared scope | FAIL | exact reason |', summary)

    def test_missing_log_does_not_masquerade_as_success(self):
        result = output('compile', 'sha', 'failure', [Path('does-not-exist.log')])
        self.assertEqual('failure', result['conclusion'])


if __name__ == '__main__':
    unittest.main()
