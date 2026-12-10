"""SemVer milestone labels with unchanged monotonic Android build numbers."""
import re

PREVIEW_BASE = re.compile(r"(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)"
                          r"-(?:dev|(?:alpha|beta|rc)\.[1-9][0-9]*)")


def assert_supported_klyro_version(case, gradle_text):
    code_match = re.search(r"\bval baseKlyroVersionCode\s*=\s*(\d+)\b", gradle_text)
    name_match = re.search(r'\bval baseKlyroVersionName\s*=\s*"([^"]+)"', gradle_text)
    case.assertIsNotNone(code_match, "Klyro base versionCode missing")
    case.assertIsNotNone(name_match, "Klyro base versionName missing")
    case.assertIsNotNone(PREVIEW_BASE.fullmatch(name_match.group(1)), "Invalid preview milestone")
    case.assertEqual(int(code_match.group(1)), 31, "Keep the Android counter baseline across minor milestones")
    case.assertIn("versionCode = finalVersionCode", gradle_text)
    case.assertIn("versionName = finalVersionName", gradle_text)
