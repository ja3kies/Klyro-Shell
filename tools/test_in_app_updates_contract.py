"""Cross-file contract checks for the signed in-app updater."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
REPO = (ROOT / "app/src/main/java/com/oryn/terminal/updates/KlyroUpdateRepository.kt").read_text()
POLICY = (ROOT / "app/src/main/java/com/oryn/terminal/updates/KlyroUpdatePolicy.kt").read_text()
INSTALLER = (ROOT / "app/src/main/java/com/oryn/terminal/updates/KlyroUpdateInstaller.kt").read_text()
SETTINGS = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroSettingsSheet.kt").read_text()
PREFERENCES = (ROOT / "app/src/main/java/com/oryn/terminal/updates/UpdateChannelPreferences.kt").read_text()
CENTER = (ROOT / "app/src/main/java/com/oryn/terminal/ui/KlyroUpdateCenter.kt").read_text()
NOTES = (ROOT / "tools/preview_release_notes.py").read_text()
GRADLE = (ROOT / "app/build.gradle.kts").read_text()
MANIFEST = (ROOT / "app/src/main/AndroidManifest.xml").read_text()
WORKFLOW = (ROOT / ".github/workflows/android-build.yml").read_text()


class InstalledIdentityContract(unittest.TestCase):
    def test_listing_archive_and_installer_compare_only_with_the_running_package(self):
        marker = 'optString("packageName") != context.packageName'
        self.assertIn("manifest." + marker, REPO)
        self.assertIn("if (" + marker + ") return null", REPO)
        self.assertIn("candidateInfo.packageName != context.packageName", INSTALLER)


class InAppUpdateContractTest(unittest.TestCase):
    def test_settings_has_both_channels_and_saved_choice(self):
        self.assertIn('putString("channel", channel.storageValue)', PREFERENCES)
        self.assertIn('getBoolean("preview_opt_in", false)', PREFERENCES)
        self.assertIn('if (previewOptedIn) UpdateChannel.fromStorage(storedChannel) else UpdateChannel.STABLE', PREFERENCES)
        self.assertIn('UpdateChannel.entries.forEachIndexed', CENTER)

    def test_settings_checks_on_entry_and_has_manual_recheck(self):
        self.assertIn('LaunchedEffect(section, updateRevision)', SETTINGS)
        self.assertIn('if (section == "updates") checkForUpdates()', SETTINGS)
        self.assertIn('onClick = onRefresh', CENTER)

    def test_stable_source_selects_latest_release_and_named_apk(self):
        self.assertIn('"$api/releases/latest"', REPO)
        self.assertNotIn("stable-latest", REPO)
        self.assertNotIn("stable-latest", WORKFLOW)
        self.assertIn('matchesStableTag(release.optString("tag_name"), candidate.version.name)', REPO)
        self.assertIn("Executors.newFixedThreadPool(2)", REPO)
        self.assertIn('findByName("klyro-shell.apk")', REPO)
        self.assertIn('findByName("klyro-update.json")', REPO)

    def test_stable_publication_requires_approved_current_main_revision(self):
        stable = WORKFLOW.split("  publish-stable-release:", 1)[1].split("  publish-preview:", 1)[0]
        self.assertIn("vars.KLYRO_STABLE_APPROVED_SHA", stable)
        self.assertIn('test "$GITHUB_SHA" = "$APPROVED_SHA"', stable)
        self.assertIn('test "$GITHUB_SHA" = "$(git rev-parse origin/main)"', stable)
        self.assertIn("vars.KLYRO_STABLE_APPROVED_APK_SHA256", stable)
        verifier = 'tools/stable_candidate.py --verify-publication release-assets'
        self.assertIn(verifier, stable)
        self.assertIn('"$GITHUB_REF_NAME" "$GITHUB_SHA" "$APPROVED_APK_SHA256"', stable)
        self.assertLess(stable.index(verifier), stable.index('gh release create'))
        self.assertIn("name: klyro-shell-stable-candidate", stable)
        self.assertNotIn("name: klyro-shell-debug", stable)

    def test_preview_is_branch_scoped_and_uses_public_release_assets(self):
        self.assertIn('releases/tags/preview-$branchHash', REPO)
        self.assertIn('manifest.optString("branch") != branch', REPO)
        self.assertIn('release.optBoolean("prerelease")', REPO)
        self.assertIn('apk.optString("browser_download_url")', REPO)
        self.assertNotIn('archive_download_url', REPO)

    def test_only_cumulative_branch_may_publish_global_preview(self):
        self.assertIn("branches: ['**']", WORKFLOW)
        preview = WORKFLOW.split("  publish-preview:", 1)[1]
        self.assertIn("github.ref_type == 'branch'", preview)
        self.assertIn("github.event_name == 'push'", preview)
        self.assertIn("github.event_name == 'workflow_dispatch'", preview)
        publish_job = preview.split("\n  settings-experiment-ui:", 1)[0]
        self.assertIn("needs: [debug-apk, update-navigation-ux-ui, settings-experiment-ui, learning-experiment-ui]", publish_job)
        cumulative_condition = publish_job.split("github.ref_name != 'experiment/cumulative-preview-20261205'", 1)[1]
        cumulative_condition = cumulative_condition.split("strategy:", 1)[0]
        self.assertIn("github.ref_name != 'integration/senior-release-20261121'", cumulative_condition)
        for job in ("update-navigation-ux-ui", "settings-experiment-ui", "learning-experiment-ui"):
            self.assertIn(f"needs.{job}.result == 'success'", cumulative_condition)
        self.assertIn("!startsWith(github.ref_name, 'experiment/')", WORKFLOW)
        self.assertIn("scope: [branch, global]", preview)
        self.assertIn('tag="preview-latest"', preview)
        self.assertIn('CONSOLIDATED_BRANCH="integration/senior-release-20261121"', preview)
        self.assertIn('"$PREVIEW_SCOPE" == global && "$GITHUB_REF_NAME" != "$CONSOLIDATED_BRANCH"', preview)
        self.assertIn('"$head_sha" != "$GITHUB_SHA"', preview)
        self.assertIn('compare/$old_sha...$GITHUB_SHA', preview)
        self.assertIn('metadata["commitSha"] != os.environ["GITHUB_SHA"]', preview)
        self.assertIn("new_code <= old_code", preview)
        self.assertIn("cancel-in-progress: false", preview)
        self.assertIn("--prerelease --latest=false", preview)
        self.assertIn('metadata["branch"] != os.environ["GITHUB_REF_NAME"]', preview)
        self.assertIn('metadata["apkSha256"] != hashlib.sha256', preview)

    def test_preview_rejects_unrelated_branch_even_with_newer_build_number(self):
        self.assertIn('releases/tags/preview-latest', REPO)
        self.assertIn('releases/tags/preview-$branchHash', REPO)
        self.assertIn('val safeBranch = KlyroUpdatePolicy.CONSOLIDATED_PREVIEW_BRANCH', REPO)
        self.assertIn('ignoreOtherBranch = true', REPO)
        self.assertIn('if (ignoreOtherBranch) return UpdateLookup.NonePublished', REPO)
        self.assertIn('git merge-base --is-ancestor 9705735f5a654df8625411c9d3d4b3a699ff9172 HEAD', WORKFLOW)
        self.assertIn('sourceBranch = manifest.optString("branch")', REPO)
        self.assertIn("publishedBranch.isBlank()", REPO)
        self.assertNotIn("Source branch: $source", SETTINGS)
        self.assertIn("UpdateReleaseNotes(candidate.releaseInfo())", CENTER)
        self.assertIn("R.string.updates_switch_preview", CENTER)

    def test_preview_release_uses_user_facing_notes_from_exact_build(self):
        self.assertIn("python3 tools/preview_release_notes.py", WORKFLOW)
        self.assertNotIn('notes_path = pathlib.Path("docs/PREVIEW_NOTES.md")', WORKFLOW)
        self.assertIn('data.update(notes_for(data["commitSha"]', NOTES)
        self.assertEqual(WORKFLOW.count("--notes-file release-assets/preview-notes.txt"), 2)
        self.assertNotIn('--notes "Signed Android build for', WORKFLOW)
        self.assertIn('previewUserNotes(manifest.optString("releaseNotes"), release.optString("body"))', REPO)

    def test_expired_preview_has_separate_message_and_recovery_action(self):
        self.assertIn('connection.responseCode in setOf(404, 410)', REPO)
        self.assertIn('stalePreview = true', REPO)
        self.assertIn("R.string.updates_retry", CENTER)
        self.assertIn('candidate != null && !stale', CENTER)
        self.assertIn('if (isUpdateBusy() || awaitingInstallerReturn || updateStalePreview ||', SETTINGS)

    def test_channel_switch_is_disabled_during_update_operations(self):
        self.assertIn('enabled = !busy', CENTER)
        self.assertIn('val busy = checking || downloading || installing', CENTER)
        self.assertIn('updateChannel != channel && !isUpdateBusy()', SETTINGS)

    def test_invalid_and_replaced_apks_are_removed_from_cache(self):
        self.assertIn('if (expected != null && actual != expected)', REPO)
        self.assertIn('source.delete()', REPO)
        self.assertIn('unverifiedDownload?.delete()', SETTINGS)
        self.assertIn('downloadedUpdate?.delete()', SETTINGS)

    def test_asset_downloads_are_bounded_and_digest_checked(self):
        self.assertIn('MAX_APK_BYTES = 250L * 1024L * 1024L', POLICY)
        self.assertIn('MAX_PREVIEW_ZIP_BYTES = 300L * 1024L * 1024L', POLICY)
        self.assertIn('actual != expected', REPO)
        self.assertIn('copyAndHashUpdate(input, output, maxBytes, deadline::check)', REPO)
        self.assertIn('sha256(file) != digest', INSTALLER)
        transfer = (ROOT / "app/src/main/java/com/oryn/terminal/updates/KlyroUpdateTransfer.kt").read_text()
        self.assertIn('total > maxBytes', transfer)
        self.assertIn('digest.update(buffer, 0, count)', transfer)

    def test_installer_checks_package_version_and_same_signer(self):
        self.assertIn('candidateInfo.packageName != context.packageName', INSTALLER)
        self.assertIn('candidateCode <= installedCode', INSTALLER)
        self.assertIn('candidateSigners.map', INSTALLER)

    def test_installer_requires_user_approved_android_handoff(self):
        self.assertIn('canRequestPackageInstalls()', INSTALLER)
        self.assertIn('ACTION_MANAGE_UNKNOWN_APP_SOURCES', INSTALLER)
        self.assertIn('Intent.ACTION_VIEW', INSTALLER)
        self.assertIn('FLAG_GRANT_READ_URI_PERMISSION', INSTALLER)

    def test_final_apk_validation_is_off_main_before_installer_handoff(self):
        click = ' '.join(SETTINGS.split('if (readyFile != null)', 1)[1]
                         .split('else if (!updateDownloading)', 1)[0].split())
        self.assertIn('Dispatchers.IO', click)
        self.assertIn('KlyroUpdateInstaller.install(', click)
        self.assertIn('context, readyFile, candidate', click)

    def test_settings_sheet_cannot_be_dismissed_mid_install_verification(self):
        dismissal = SETTINGS.split('val canDismissSheet =', 1)[1].split('BackHandler', 1)[0]
        self.assertIn('!updateInstalling', dismissal)

    def test_update_check_channel_and_install_actions_share_busy_guard(self):
        self.assertIn('fun isUpdateBusy() = updateChecking || updateDownloading || updateInstalling', SETTINGS)
        self.assertIn('!updatePreferences.permits(candidate.channel)) return@action', SETTINGS)

    def test_latest_assets_must_be_uploaded_under_the_release(self):
        self.assertIn('asset.optString("state") == "uploaded"', REPO)
        self.assertIn('releases/download/$tag/$filename', REPO)
        self.assertIn('if (latest.published()?.partialCheck != true)', SETTINGS)

    def test_post_install_receipt_is_consumed_only_on_idle_foreground_home(self):
        main = (ROOT / "app/src/main/java/com/oryn/terminal/MainActivity.kt").read_text()
        journal = (ROOT / "app/src/main/java/com/oryn/terminal/updates/UpdateReleaseJournal.kt").read_text()
        self.assertIn('if (idleHome && updateForeground && installedReleaseNotes == null)', main)
        self.assertIn('takeInstalledNotes(', main)
        self.assertIn('completedUpdate(previous, candidate, installed', journal)
        self.assertIn('store.edit().remove(PENDING).putLong(PRESENTED, installed.code)', journal)

    def test_history_is_separate_from_install_sources(self):
        self.assertIn('fun stableHistory(): List<UpdateReleaseInfo>', REPO)
        self.assertIn('if (section != "updates" || !showingUpdateHistory)', SETTINGS)
        self.assertIn('updateJournal.observed(channel)', SETTINGS)
        self.assertIn('if (updateHistoryLoading)', SETTINGS)
        self.assertNotIn('check(releaseHistory', SETTINGS)

    def test_file_provider_is_confined_to_update_cache(self):
        self.assertIn('android:exported="false"', MANIFEST)
        self.assertIn('android:grantUriPermissions="true"', MANIFEST)
        self.assertIn('path="updates/"', (ROOT / "app/src/main/res/xml/klyro_update_file_paths.xml").read_text())

    def test_ci_embeds_branch_and_stable_semver_override(self):
        self.assertIn('buildConfigField("String", "UPDATE_BRANCH"', GRADLE)
        self.assertIn('GITHUB_HEAD_REF', GRADLE)
        self.assertIn('KLYRO_RELEASE_VERSION_NAME', GRADLE)
        self.assertIn("tags: ['v*']", WORKFLOW)

    def test_stable_release_matches_main_tip_and_approved_apk_digest(self):
        self.assertIn('test "$GITHUB_SHA" = "$(git rev-parse origin/main)"', WORKFLOW)
        self.assertIn('klyro-shell.apk', WORKFLOW)
        verifier = (ROOT / "tools/stable_candidate.py").read_text()
        self.assertIn('apk_sha256(apk) != approved_digest', verifier)
        self.assertIn('update.get("apkSha256") != approved_digest', verifier)
        self.assertIn('hashes != [approved_digest]', verifier)
        self.assertIn('contents: write', WORKFLOW)


if __name__ == "__main__":
    unittest.main()
