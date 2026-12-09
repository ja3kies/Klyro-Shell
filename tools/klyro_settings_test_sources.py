"""Shared source loader for Settings contracts after Compose section extraction."""
from pathlib import Path

SETTINGS_FILES = (
    "KlyroSettingsSheet.kt",
    "KlyroAppearanceThemeSection.kt",
    "KlyroSettingsComponents.kt",
    "KlyroSettingsSections.kt",
    "KlyroSettingsInfoSections.kt",
)


def read_settings_sources(ui: Path) -> str:
    """Return all Settings implementation sources in stable architectural order."""
    return "\n".join((ui / name).read_text(encoding="utf-8") for name in SETTINGS_FILES)
