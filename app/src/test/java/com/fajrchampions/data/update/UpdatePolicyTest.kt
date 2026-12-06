package com.fajrchampions.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    @Test
    fun newerVersionCodeIsAvailableAndSameOrLowerIsNot() {
        assertTrue(UpdatePolicy.isNewerVersion(1L, 2L))
        assertFalse(UpdatePolicy.isNewerVersion(2L, 2L))
        assertFalse(UpdatePolicy.isNewerVersion(3L, 2L))
    }

    @Test
    fun findsExpectedApkAssetAndReturnsNullWhenMissing() {
        val expected = GitHubReleaseAsset("app-release.apk", "https://example.com/app.apk")
        val assets = listOf(
            GitHubReleaseAsset("checksums.txt", "https://example.com/checksums.txt"),
            expected
        )

        assertEquals(expected, UpdatePolicy.findApkAsset(assets))
        assertEquals(expected, UpdatePolicy.requireApkAsset(assets))
        assertNull(UpdatePolicy.findApkAsset(assets.filterNot { it.name == "app-release.apk" }))

        try {
            UpdatePolicy.requireApkAsset(assets.filterNot { it.name == "app-release.apk" })
            throw AssertionError("Missing APK asset should fail")
        } catch (error: UpdateException) {
            assertEquals(
                "The latest GitHub release does not contain app-release.apk.",
                error.message
            )
        }
    }

    @Test
    fun acceptsOnlyHttpsAssetsFromThisRepositoryReleasePath() {
        val allowed =
            "https://github.com/Mohamedirfan4739/Al-Fajr-Squad/releases/download/v1.0.0/app-release.apk"

        assertEquals(allowed, UpdatePolicy.validateAssetDownloadUrl(allowed))
        listOf(
            "http://github.com/Mohamedirfan4739/Al-Fajr-Squad/releases/download/v1.0.0/app-release.apk",
            "https://example.com/Mohamedirfan4739/Al-Fajr-Squad/releases/download/v1.0.0/app-release.apk",
            "https://github.com/other/repo/releases/download/v1.0.0/app-release.apk"
        ).forEach { url ->
            try {
                UpdatePolicy.validateAssetDownloadUrl(url)
                throw AssertionError("Untrusted APK URL should fail: $url")
            } catch (_: UpdateException) {
                // Expected for non-HTTPS or non-repository asset URLs.
            }
        }
    }

    @Test
    fun mapsKnownAndUnexpectedErrorsToUsefulMessages() {
        assertEquals(
            "Release asset missing.",
            UpdatePolicy.errorMessage(UpdateException("Release asset missing."))
        )
        assertEquals(
            "Couldn't check for updates. Please try again later.",
            UpdatePolicy.errorMessage(IllegalStateException("offline"))
        )
    }
}
