package com.yuka.musicplayer.core.prefs

import com.yuka.musicplayer.testing.FakeSharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPreferencesTest {

    @Test
    fun migrate_copiesLegacyToTargetWhenTargetIsEmpty() {
        val legacy = FakeSharedPreferences(mutableMapOf(
            "music_root_directory" to "/storage/emulated/0/Music",
            "first_run_completed" to true,
            "sample_rate_pref" to 96000
        ))
        val target = FakeSharedPreferences(mutableMapOf())

        val result = AppPreferences.migrate(legacy, target)
        assertTrue(result)
        assertEquals("/storage/emulated/0/Music", target.getString("music_root_directory", null))
        assertTrue(target.getBoolean("first_run_completed", false))
        assertEquals(96000, target.getInt("sample_rate_pref", 0))
        assertTrue(target.getBoolean(AppPreferences.KEY_PREFS_UNIFIED, false))
    }

    @Test
    fun migrate_preservesTargetValuesOverLegacyValues() {
        // Target has newer user settings in KewMobilePrefs; legacy has older settings
        val legacy = FakeSharedPreferences(mutableMapOf(
            "music_root_directory" to "/storage/emulated/0/OldMusic",
            "legacy_only_key" to "from_legacy"
        ))
        val target = FakeSharedPreferences(mutableMapOf(
            "music_root_directory" to "/storage/emulated/0/NewFlacCollection"
        ))

        val result = AppPreferences.migrate(legacy, target)
        assertTrue(result)
        // Target must NOT be overwritten by legacy!
        assertEquals("/storage/emulated/0/NewFlacCollection", target.getString("music_root_directory", null))
        assertEquals("from_legacy", target.getString("legacy_only_key", null))
        assertTrue(target.getBoolean(AppPreferences.KEY_PREFS_UNIFIED, false))
    }

    @Test
    fun migrate_isIdempotentWhenAlreadyUnified() {
        val legacy = FakeSharedPreferences(mutableMapOf(
            "music_root_directory" to "/storage/emulated/0/OldMusic"
        ))
        val target = FakeSharedPreferences(mutableMapOf(
            AppPreferences.KEY_PREFS_UNIFIED to true,
            "music_root_directory" to "/storage/emulated/0/CurrentMusic"
        ))

        val result = AppPreferences.migrate(legacy, target)
        assertFalse("Migration should return false when already unified", result)
        assertEquals("/storage/emulated/0/CurrentMusic", target.getString("music_root_directory", null))
    }

    @Test
    fun inPlaceUpdate_preservesUnifiedUserSettingsPeqAndDynamicsCustomProfile() {
        val legacyPrefs = FakeSharedPreferences(
            mutableMapOf(
                AppPreferences.KEY_MUSIC_ROOT_DIRECTORY to "/storage/emulated/0/OldMusic",
                "theme_mode" to "LIGHT"
            )
        )
        val unifiedPrefs = FakeSharedPreferences(
            mutableMapOf(
                AppPreferences.KEY_PREFS_UNIFIED to true,
                AppPreferences.KEY_MUSIC_ROOT_DIRECTORY to "/storage/emulated/0/HiResFLAC",
                "theme_mode" to "DARK",
                "peq_user_presets_json" to """[{"id":"u1","name":"My IEM"}]""",
                "comp_saved_custom_profile_json" to """{"name":"Night Custom","downRatio":3.5}""",
                "vol_dac_jcally_jm6_pro" to 0.62f
            )
        )

        val migrated = AppPreferences.migrate(legacyPrefs, unifiedPrefs)

        assertFalse("Already-unified prefs must not re-run legacy migration on app update", migrated)
        assertEquals("/storage/emulated/0/HiResFLAC", unifiedPrefs.getString(AppPreferences.KEY_MUSIC_ROOT_DIRECTORY, null))
        assertEquals("DARK", unifiedPrefs.getString("theme_mode", null))
        assertEquals("""[{"id":"u1","name":"My IEM"}]""", unifiedPrefs.getString("peq_user_presets_json", null))
        assertEquals("""{"name":"Night Custom","downRatio":3.5}""", unifiedPrefs.getString("comp_saved_custom_profile_json", null))
        assertEquals(0.62f, unifiedPrefs.getFloat("vol_dac_jcally_jm6_pro", 0f), 1e-5f)
    }
}
