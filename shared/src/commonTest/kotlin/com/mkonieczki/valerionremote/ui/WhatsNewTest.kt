package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue


class WhatsNewTest {
    private fun feature(title: String, devices: Set<DeviceKind>, spot: SettingsSpot? = null) =
        WhatsNewFeature(title, "", WhatsNewIcon.VolumeKeys, spot, devices)

    private val everyone = feature("Everyone", DeviceKind.entries.toSet(), SettingsSpot.VolumeKeys)
    private val r14 = WhatsNewRelease(14, "1.12", listOf(everyone))
    private val r16 = WhatsNewRelease(16, "1.14", listOf(everyone))
    private val releases = listOf(r14, r16)

    @Test
    fun `an update to a release with an entry shows it once`() {
        assertEquals(r14, whatsNewToShow(releases, currentVersion = 14, lastSeen = null, freshInstall = false))
        assertEquals(null, whatsNewToShow(releases, currentVersion = 14, lastSeen = 14, freshInstall = false))
    }

    @Test
    fun `a fresh install shows nothing`() {
        assertEquals(null, whatsNewToShow(releases, currentVersion = 14, lastSeen = null, freshInstall = true))
    }

    @Test
    fun `a release without an entry shows nothing new`() {
        assertEquals(null, whatsNewToShow(releases, currentVersion = 15, lastSeen = 14, freshInstall = false))
    }

    @Test
    fun `skipping releases shows the newest entry`() {
        assertEquals(r16, whatsNewToShow(releases, currentVersion = 17, lastSeen = 13, freshInstall = false))
    }

    @Test
    fun `entries for later versions wait`() {
        assertEquals(null, whatsNewToShow(releases, currentVersion = 13, lastSeen = null, freshInstall = false))
    }

    private val fold = feature("Fold", setOf(DeviceKind.Foldable))
    private val tablet = feature("Tablet", setOf(DeviceKind.Tablet), SettingsSpot.TabletMode)
    private val mixed = listOf(
        WhatsNewRelease(14, "1.12", listOf(everyone)),
        WhatsNewRelease(15, "1.13", listOf(fold, tablet)),
    )

    @Test
    fun `each device sees only the features meant for it`() {
        assertEquals(listOf(fold), whatsNewToShow(mixed, 15, lastSeen = 14, freshInstall = false, device = DeviceKind.Foldable)?.features)
        assertEquals(listOf(tablet), whatsNewToShow(mixed, 15, lastSeen = 14, freshInstall = false, device = DeviceKind.Tablet)?.features)
    }

    @Test
    fun `a phone shows nothing for a release with nothing for phones`() {
        assertNull(whatsNewToShow(mixed, 15, lastSeen = 14, freshInstall = false, device = DeviceKind.Phone))
    }

    @Test
    fun `a phone skipping that release still hears about the one before`() {
        assertEquals(14L, whatsNewToShow(mixed, 15, lastSeen = 13, freshInstall = false, device = DeviceKind.Phone)?.versionCode)
    }

    @Test
    fun `Show me goes to the first feature that has a place in Settings`() {
        assertNull(WhatsNewRelease(15, "1.13", listOf(fold)).showMeSpot)
        assertEquals(SettingsSpot.TabletMode, WhatsNewRelease(15, "1.13", listOf(fold, tablet)).showMeSpot)
    }

    @Test
    fun `1_13 tells foldables and tablets and no one else`() {
        val r = WhatsNewReleases.single { it.versionCode == 15L }
        assertTrue(r.features.all { DeviceKind.Phone !in it.devices })
        assertEquals(setOf(DeviceKind.Foldable, DeviceKind.Tablet), r.features.flatMap { it.devices }.toSet())
    }

    @Test
    fun `device kind - a hinge means foldable and a big tablet means tablet and the rest phones`() {
        assertEquals(DeviceKind.Foldable, deviceKind(foldable = true, tabletShortestSide = null))
        assertEquals(DeviceKind.Tablet, deviceKind(foldable = false, tabletShortestSide = androidx.compose.ui.unit.Dp(834f)))
        assertEquals(DeviceKind.Phone, deviceKind(foldable = false, tabletShortestSide = androidx.compose.ui.unit.Dp(744f)))
        assertEquals(DeviceKind.Phone, deviceKind(foldable = false, tabletShortestSide = null))
    }

    @Test
    fun `1_20 tells every Android device about help and Show me goes to the Help box`() {
        for (kind in DeviceKind.entries) {
            val shown = whatsNewToShow(WhatsNewReleases, currentVersion = 22, lastSeen = 21, freshInstall = false, device = kind)
            assertEquals("1.20", shown?.versionName)
            assertEquals(SettingsSpot.Help, shown?.showMeSpot)
        }
    }

    @Test
    fun `the iPhone app counts its own versions - help is told in 1_0_3 and nothing before it`() {
        val ios = AppInstall(versionCode = 4, freshInstall = false, ios = true)
        val releases = whatsNewReleasesFor(ios)
        assertEquals("1.0.3", whatsNewToShow(releases, currentVersion = 4, lastSeen = 3, freshInstall = false)?.versionName)
        assertNull(whatsNewToShow(releases, currentVersion = 3, lastSeen = null, freshInstall = false))
        // Android's entries (version codes 14, 15, 22) never reach an iPhone, whatever its build number.
        assertTrue(releases.none { it.versionName.startsWith("1.1") || it.versionName == "1.20" })
    }

    @Test
    fun `Android gets Android's list`() {
        assertEquals(WhatsNewReleases, whatsNewReleasesFor(AppInstall(versionCode = 22, freshInstall = false)))
    }
}
