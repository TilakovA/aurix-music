package com.aurix.music

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Covers the pure math behind shake-to-skip (see [gForce] in MainActivity.kt),
 *  independent of any real accelerometer or Android sensor framework. */
class ShakeDetectionTest {

    @Test
    fun `device at rest reads close to 1g, well under the shake threshold`() {
        // A phone sitting still only measures Earth's own gravity on one axis.
        val atRest = gForce(0f, 0f, 9.80665f)
        assertTrue("expected ~1g at rest, got $atRest", atRest in 0.9..1.1)
        assertFalse(atRest > SHAKE_THRESHOLD_G)
    }

    @Test
    fun `a firm shake crosses the threshold`() {
        // A sharp shake easily exceeds 2.7g on a combination of axes.
        val shaken = gForce(20f, 20f, 20f)
        assertTrue("expected a firm shake to cross ${SHAKE_THRESHOLD_G}g, got $shaken", shaken > SHAKE_THRESHOLD_G)
    }

    @Test
    fun `normal handling - walking, pocket movement - stays under the threshold`() {
        // Everyday jostling rarely exceeds ~1.5-2g; this should not trigger a skip.
        val handled = gForce(3f, 4f, 9f)
        assertFalse("ordinary handling should not read as a shake, got $handled", handled > SHAKE_THRESHOLD_G)
    }

    @Test
    fun `gForce is symmetric regardless of axis sign`() {
        // Direction doesn't matter, only magnitude - shaking left vs right
        // should register the same.
        val positive = gForce(15f, 0f, 0f)
        val negative = gForce(-15f, 0f, 0f)
        assertTrue(kotlin.math.abs(positive - negative) < 0.0001)
    }
}
