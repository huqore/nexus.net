package net.nexus.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppThemeTest {
    @Test fun whoHadTheRgbThemeGetsAsh() = assertEquals(AppTheme.ASH, AppTheme.fromId("rgb"))
    @Test fun whoHadTheBlackThemeGetsWhite() = assertEquals(AppTheme.WHITE_SCREEN, AppTheme.fromId("black_screen"))
    @Test fun everyParticleIsFoundByItsOwnId() = CustomParticles.entries.forEach { assertEquals(it, CustomParticles.fromId(it.id)) }
    @Test fun everyThemeIsFoundByItsOwnId() = AppTheme.entries.forEach { assertEquals(it, AppTheme.fromId(it.id)) }
}
