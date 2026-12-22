package dev.ringworld.client;

import net.minecraft.client.player.LocalPlayer;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Optional Sable ("Create: Aeronautics") sublevel detection, by reflection so
 * the mod neither depends on Sable nor ships against it.
 *
 * <p>Sable keeps each sublevel in its own plot of the level, and an entity
 * standing on a moving contraption is moved into that plot's coordinate space.
 * Such an entity is not in the ring chart at all, so the inertial look
 * anchoring must leave its view alone: a sublevel that happens to sit near the
 * ring's spin axis would otherwise drive the view rotation from coordinates
 * that mean nothing.</p>
 *
 * <p>Uses Sable's own containment query — {@code Sable.HELPER.getContainingClient(Entity)}
 * (chunk-plot based, the same test Sable uses to decide what a position
 * belongs to). Without Sable, or if its API has moved, the probe simply reports
 * nothing and the rest of the anchoring keeps working.</p>
 */
public final class SableSubLevelProbe {
    private static volatile MethodHandle containing;
    private static volatile boolean resolved;

    private SableSubLevelProbe() { }

    /** True when the player is inside a Sable sublevel's plot (never on a non-Sable client). */
    public static boolean insideSubLevel(LocalPlayer player) {
        MethodHandle handle = handle();
        if (handle == null) return false;
        try {
            return handle.invoke(player) != null;
        } catch (Throwable failure) {
            // Unknown/changed Sable ABI: go inert instead of failing every frame.
            containing = null;
            return false;
        }
    }

    private static MethodHandle handle() {
        if (!resolved) resolve();
        return containing;
    }

    private static synchronized void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            ClassLoader loader = SableSubLevelProbe.class.getClassLoader();
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity", false, loader);
            Class<?> subLevel = Class.forName("dev.ryanhcode.sable.sublevel.ClientSubLevel", false, loader);
            Class<?> sable = Class.forName("dev.ryanhcode.sable.Sable", false, loader);
            var helperField = sable.getField("HELPER");
            Object helper = helperField.get(null);
            if (helper == null) return;
            MethodHandle raw = MethodHandles.publicLookup()
                    .findVirtual(helperField.getType(), "getContainingClient",
                            MethodType.methodType(subLevel, entity));
            containing = raw.bindTo(helper).asType(MethodType.methodType(Object.class, entity));
        } catch (Throwable absentOrChanged) {
            containing = null;
        }
    }
}
