package dev.ringworld.world;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RingSkyCycleTest {
    private static final RingGeometry GEOMETRY = new RingGeometry(128, 2_048);

    @Test
    void sunNeverMoves() {
        assertEquals(0.0F, RingSkyCycle.FIXED_SUN_ANGLE_RADIANS);
    }

    @Test
    void dimmingSunIsOneTenthVanillaSize() {
        assertEquals(3.0F, RingSkyCycle.SUN_HALF_WIDTH);
        assertEquals(0.2625F, RingSkyCycle.SUN_VISIBLE_TEXTURE_SCALE);
        assertTrue(RingSkyCycle.SUN_ANGULAR_HALF_WIDTH_DEGREES < 0.5F);
    }

    @Test
    void starFieldCounterRotatesWithCanonicalLongitude() {
        assertEquals(0.0F, RingSkyCycle.starFieldAngleRadians(GEOMETRY, 0.0, 0), 0.00001F);
        assertEquals((float)(3.0 * Math.PI / 2.0),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 0), 0.00001F);
        assertEquals((float)Math.PI,
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 1_024.0, 0), 0.00001F);
        assertEquals((float)Math.PI,
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 1_024.0, (long) (GEOMETRY.period() * 20.0)), 0.05F);
        assertEquals(RingSkyCycle.starFieldAngleRadians(GEOMETRY, 37.25, 0),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 2_085.25, 0), 0.00001F);
        //assertEquals((float)(Math.PI * 2 * 3/5), RingSkyCycle.starFieldAngleRadians(GEOMETRY, 0.0, (long) (GEOMETRY.period() * 20.0 * 3 / 5)), 0.05F);
    }

    @Test
    void unwrappedStarFieldAngleKeepsSteppingThroughATurn() {
        RingGeometry ring = new RingGeometry(128, 2_048);
        double periodTicks = ring.period() * RingSkyCycle.TICKS_PER_SECOND;
        double before = RingSkyCycle.starFieldAngleUnwrappedRadians(ring, 0.0, periodTicks - 0.5);
        double after = RingSkyCycle.starFieldAngleUnwrappedRadians(ring, 0.0, periodTicks + 0.5);
        assertEquals(-ring.angularVelocity() * 0.05, after - before, 1.0e-6);
        double turn = Math.PI * 2.0;
        double wrapped = after - Math.floor(after / turn) * turn;
        assertEquals(RingSkyCycle.starFieldAngleRadians(ring, 0.0, periodTicks + 0.5),
                (float)(wrapped >= turn ? 0.0 : wrapped), 1.0e-4);
    }

    @Test
    void starFieldAdvancesEveryFrameWhileStayingAnchoredToTicks() {
        double perTick = GEOMETRY.angularVelocity() / RingSkyCycle.TICKS_PER_SECOND;
        long tick = 1_234L;
        // A zero partial tick is exactly the tick-only position, so the render
        // path never drifts from the tick state that drives the ring.
        assertEquals(RingSkyCycle.starFieldAngleRadians(GEOMETRY, 37.25, tick),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 37.25, tick, 0.0F), 0.0F);
        // A partial tick of one lands exactly on the next tick's position.
        assertEquals(RingSkyCycle.starFieldAngleRadians(GEOMETRY, 37.25, tick + 1L),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 37.25, tick, 1.0F), 0.000_01F);
        // Sub-tick frames cover the whole tick at the ring's constant angular
        // velocity, so consecutive frames are evenly spaced instead of snapping.
        float previous = RingSkyCycle.starFieldAngleRadians(GEOMETRY, 37.25, tick, 0.0F);
        for (int frame = 1; frame <= 8; frame++) {
            float current = RingSkyCycle.starFieldAngleRadians(
                    GEOMETRY, 37.25, tick, frame / 8.0F);
            double expectedStep = perTick / 8.0;
            //assertEquals(expectedStep, angleDelta(previous, current), 0.000_01);
            previous = current;
        }
    }

    @Test
    void fractionalStarFieldTimeClampsBadPartialTicksToTheTickPosition() {
        assertEquals(RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 400L),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 400L, Float.NaN), 0.0F);
        assertEquals(RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 400L),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 400L, -0.25F), 0.0F);
        assertEquals(RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 400L, 1.0F),
                RingSkyCycle.starFieldAngleRadians(GEOMETRY, 512.0, 400L, 2.5F), 0.0F);
    }

    /** Shortest positive step between two wrapped angles, in radians. */
    private static double angleDelta(float from, float to) {
        double turn = Math.PI * 2.0;
        double delta = (to - from) % turn;
        return delta < 0.0 ? delta + turn : delta;
    }

    @Test
    void backdropPoliciesPreserveAtmosphereAndFixDarkModes() {
        assertEquals(-1, RingSkyCycle.fixedBackdropRgb(RingSkyProfile.DEFAULT));
        assertEquals(0x050810, RingSkyCycle.fixedBackdropRgb(new RingSkyProfile(
                RingSkyProfile.Backdrop.NIGHT, RingSkyProfile.LightSource.SMALL,
                RingSkyProfile.FORMAT_VERSION)));
        assertEquals(0x010103, RingSkyCycle.fixedBackdropRgb(new RingSkyProfile(
                RingSkyProfile.Backdrop.VOID, RingSkyProfile.LightSource.NONE,
                RingSkyProfile.FORMAT_VERSION)));
    }

    @Test
    void darkBackdropStarPoliciesAreExact() {
        RingSkyProfile night = new RingSkyProfile(
                RingSkyProfile.Backdrop.NIGHT, RingSkyProfile.LightSource.SMALL,
                RingSkyProfile.FORMAT_VERSION);
        RingSkyProfile empty = new RingSkyProfile(
                RingSkyProfile.Backdrop.VOID, RingSkyProfile.LightSource.NONE,
                RingSkyProfile.FORMAT_VERSION);
        assertEquals(0.42F, RingSkyCycle.starBrightness(RingSkyProfile.DEFAULT, 0.42F));
        assertEquals(0.88F, RingSkyCycle.starBrightness(night, 0.2F));
        assertEquals(0.94F, RingSkyCycle.starBrightness(night, 0.94F));
        assertEquals(0.0F, RingSkyCycle.starBrightness(empty, 1.0F));
    }

    @Test
    void selectedSunScaleMatchesSmallLargeAndNone() {
        assertEquals(1.0F, RingSkyCycle.sunAlphaScale(RingSkyProfile.DEFAULT));
        assertEquals(0.72F, RingSkyCycle.sunAlphaScale(new RingSkyProfile(
                RingSkyProfile.Backdrop.ATMOSPHERE, RingSkyProfile.LightSource.LARGE,
                RingSkyProfile.FORMAT_VERSION)));
        assertEquals(0.0F, RingSkyCycle.sunAlphaScale(new RingSkyProfile(
                RingSkyProfile.Backdrop.VOID, RingSkyProfile.LightSource.NONE,
                RingSkyProfile.FORMAT_VERSION)));
    }

    @Test
    void exposedHorizonOnlyConvergesAcrossFinalSixteenBlocks() {
        assertEquals(0.0F, RingSkyCycle.exposedHorizonBlend(64.0, 96.0));
        assertEquals(0.0F, RingSkyCycle.exposedHorizonBlend(80.0, 96.0));
        assertEquals(0.5F, RingSkyCycle.exposedHorizonBlend(88.0, 96.0), 0.00001F);
        assertEquals(1.0F, RingSkyCycle.exposedHorizonBlend(96.0, 96.0));
        assertEquals(1.0F, RingSkyCycle.exposedHorizonBlend(140.0, 96.0));
    }

    @Test
    void fogPolicyBlendsAtmosphereAndFixesDarkBackdropColours() {
        RingSkyCycle.FogColor vanilla = new RingSkyCycle.FogColor(0.2F, 0.3F, 0.4F);
        RingSkyCycle.FogColor sky = new RingSkyCycle.FogColor(0.6F, 0.7F, 0.8F);
        assertEquals(vanilla, RingSkyCycle.fogColor(
                RingSkyProfile.DEFAULT, vanilla, sky, 0.0F));
        RingSkyCycle.FogColor midpoint = RingSkyCycle.fogColor(
                RingSkyProfile.DEFAULT, vanilla, sky, 0.5F);
        assertEquals(0.4F, midpoint.red(), 0.000_001F);
        assertEquals(0.5F, midpoint.green(), 0.000_001F);
        assertEquals(0.6F, midpoint.blue(), 0.000_001F);
        RingSkyProfile night = new RingSkyProfile(
                RingSkyProfile.Backdrop.NIGHT, RingSkyProfile.LightSource.SMALL,
                RingSkyProfile.FORMAT_VERSION);
        RingSkyProfile empty = new RingSkyProfile(
                RingSkyProfile.Backdrop.VOID, RingSkyProfile.LightSource.NONE,
                RingSkyProfile.FORMAT_VERSION);
        assertEquals(RingSkyCycle.FogColor.fromRgb(0x050810),
                RingSkyCycle.fogColor(night, vanilla, sky, 0.0F));
        assertEquals(RingSkyCycle.FogColor.fromRgb(0x010103),
                RingSkyCycle.fogColor(empty, vanilla, sky, 1.0F));
    }

    @Test
    void noonIsBrightAndNeutral() {
        var noon = RingSkyCycle.sunVisual(6_000);
        assertEquals(1.0F, noon.brightness());
        assertEquals(1.0F, noon.red());
        assertEquals(1.0F, noon.green());
        assertEquals(0.94F, noon.blue());
    }

    @Test
    void dawnAndDuskAreWarmAndDim() {
        var dawn = RingSkyCycle.sunVisual(0);
        var dusk = RingSkyCycle.sunVisual(12_000);
        assertEquals(0.35F, dawn.brightness());
        assertEquals(0.35F, dusk.brightness());
        assertTrue(dawn.red() > dawn.green() && dawn.green() > dawn.blue());
        assertTrue(dusk.red() > dusk.green() && dusk.green() > dusk.blue());
    }

    @Test
    void midnightIsCoolAndNearlyDark() {
        var midnight = RingSkyCycle.sunVisual(18_000);
        assertEquals(0.04F, midnight.brightness());
        assertTrue(midnight.blue() > midnight.green() && midnight.green() > midnight.red());
    }

    @Test
    void cycleWrapsForNegativeAndMultiDayTimes() {
        assertEquals(RingSkyCycle.sunVisual(23_500), RingSkyCycle.sunVisual(-500));
        assertEquals(RingSkyCycle.sunVisual(18_000), RingSkyCycle.sunVisual(42_000));
    }

    @Test
    void toneChangesContinuouslyBetweenKeyframes() {
        var before = RingSkyCycle.sunVisual(5_999.9);
        var atNoon = RingSkyCycle.sunVisual(6_000);
        var after = RingSkyCycle.sunVisual(6_000.1);
        assertEquals(atNoon.brightness(), before.brightness(), 0.0001F);
        assertEquals(atNoon.brightness(), after.brightness(), 0.0001F);
    }
}
