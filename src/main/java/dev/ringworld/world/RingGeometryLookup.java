package dev.ringworld.world;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * Side-neutral access to the active ring geometry for common code that also
 * runs on the client.
 *
 * <p>A common (main source set) mixin cannot reference the client-only
 * {@code ClientRingState}, so the dedicated client installs its geometry
 * supplier once during client bootstrap ({@link #installClientGeometry}).
 * Server-side callers keep using
 * {@link dev.ringworld.server.RingWorldServer#geometryFor}.</p>
 */
public final class RingGeometryLookup {
    private static volatile Supplier<RingGeometry> clientSupplier;

    private RingGeometryLookup() { }

    /** Installs the client's current-geometry supplier; call once per client. */
    public static void installClientGeometry(Supplier<RingGeometry> supplier) {
        clientSupplier = Objects.requireNonNull(supplier, "client geometry supplier");
    }

    /** The client's current ring geometry, or {@code null} outside a ring world. */
    public static RingGeometry clientGeometry() {
        Supplier<RingGeometry> supplier = clientSupplier;
        return supplier == null ? null : supplier.get();
    }
}
