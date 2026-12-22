package dev.ringworld.world;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RingAxisFlightTest {
    @Test void arrivingRemoteUsesObserversImageWithoutSnappingOrdinarySeamSteps() {
        var ring = new RingGeometry(128, 2048);
        assertEquals(-511.5, RingAxisFlight.remoteArrivalX(ring, -511.5, 512.5, 1536.5));
        assertEquals(512.5, RingAxisFlight.remoteArrivalX(ring, 510, 1536.5, 512.5));
        assertEquals(2560.5, RingAxisFlight.remoteArrivalX(ring, 2560, 1536, 512.5));
        assertTrue(Double.isNaN(RingAxisFlight.remoteArrivalX(ring, -1, -0.5, 0.5)));
        assertTrue(Double.isNaN(RingAxisFlight.remoteArrivalX(ring, 2049, 2048.5, 2047.5)));
    }

    @Test void glidingRotationIsFiniteEvenWhenTheNormalizedDotRoundsOutsideTheUnitInterval() {
        double look = 0.4053289592266083;
        double motion = 0.1505;
        double normalized = look * motion / Math.sqrt((look * look) * (motion * motion));
        assertTrue(Double.isNaN(Math.acos(normalized)));
        assertEquals(0.0, Math.acos(RingAxisFlight.glideCosine(normalized)));
        assertEquals(Math.PI, Math.acos(RingAxisFlight.glideCosine(-normalized)));
        for (double valid : new double[]{-1, -0.75, 0, 0.75, 1}) {
            assertEquals(valid, RingAxisFlight.glideCosine(valid));
        }
    }

    @Test void onlyAscendingStepsCrossAndLegacyLowCeilingsStayUntouched() {
        var g = new RingGeometry(128, 2048);
        double c = g.physicalCenterY();
        assertFalse(RingAxisFlight.crossing(g.netherTorus(), 319, c - 0.4, c));
        assertTrue(RingAxisFlight.crossing(g, 319, c - 0.4, c));
        assertFalse(RingAxisFlight.crossing(g, 319, c, c + 1));
        assertFalse(RingAxisFlight.crossing(g, 319, c + 1, c - 1));
        assertFalse(RingAxisFlight.crossing(g, 319, c - 35, c + 1));
        assertFalse(RingAxisFlight.crossing(g, c - 10, c - 1, c + 1));
    }

    @Test void smoothingIsClampedAndMonotonic() {
        assertEquals(0.0, RingAxisFlight.smooth(-2.0), 0.0);
        assertEquals(1.0, RingAxisFlight.smooth(2.0), 0.0);
        assertEquals(0.5, RingAxisFlight.smooth(0.5), 1.0e-12);
    }
}
