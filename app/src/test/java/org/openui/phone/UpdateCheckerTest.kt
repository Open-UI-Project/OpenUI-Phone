package org.openui.phone

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.openui.phone.util.UpdateChecker

class UpdateCheckerTest {

  @Test
  fun newerPatchVersionIsDetected() {
    assertTrue(UpdateChecker.isNewer("3.0.1", "3.0.0"))
  }

  @Test
  fun sameVersionIsNotNewer() {
    assertFalse(UpdateChecker.isNewer("3.0.0", "3.0.0"))
  }

  @Test
  fun olderVersionIsNotNewer() {
    assertFalse(UpdateChecker.isNewer("2.0.3", "3.0.0"))
  }

  @Test
  fun vPrefixIsHandled() {
    assertTrue(UpdateChecker.isNewer("v3.1.0", "3.0.0"))
  }

  @Test
  fun majorBumpWins() {
    assertTrue(UpdateChecker.isNewer("4.0", "3.9.9"))
  }

  @Test
  fun prereleaseSuffixIsIgnoredForNumericComparison() {
    assertTrue(UpdateChecker.isNewer("3.0.1-beta", "3.0.0"))
  }
}