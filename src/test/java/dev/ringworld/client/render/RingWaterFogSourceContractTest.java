package dev.ringworld.client.render;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Source-ABI guard for the submerged Atlas water fog and its retired air haze. */
class RingWaterFogSourceContractTest {
    private static final Path ROOT = findProjectRoot();

    @Test
    void submergedAtlasDropsAirHazeAndAppliesTheLiveWaterFog() throws IOException {
        String shader = read(
                "src/client/resources/assets/ringworld/shaders/core/ring_surface.fsh");
        String descriptor = read(
                "src/client/resources/assets/ringworld/shaders/core/ring_surface.json");
        String renderer = read(
                "src/client/java/dev/ringworld/client/render/RingSurfaceTextureRenderer.java");
        String gpu = read(
                "src/client/java/dev/ringworld/client/render/RingSurfaceGpu.java");

        assertTrue(shader.contains("#moj_import <fog.glsl>"));
        assertTrue(shader.contains("uniform float FogStart;"));
        assertTrue(shader.contains("uniform float FogEnd;"));
        assertTrue(shader.contains("uniform int FogShape;"));
        assertTrue(shader.contains("uniform float RingWorldWaterFog;"));
        assertTrue(shader.contains("float waterFog = clamp(RingWorldWaterFog, 0.0, 1.0);"));
        assertTrue(shader.contains("reveal = mix(airReveal, 1.0, waterFog)"));
        assertTrue(shader.contains(
                "linear_fog(shaded, fog_distance(surfaceView, FogShape)"));
        assertTrue(descriptor.contains("\"FogStart\""));
        assertTrue(descriptor.contains("\"FogEnd\""));
        assertTrue(descriptor.contains("\"FogShape\""));
        assertTrue(descriptor.contains("\"RingWorldWaterFog\""));
        assertTrue(renderer.contains("shader.safeGetUniform(\"RingWorldWaterFog\")"));
        assertTrue(renderer.contains("FogType.WATER ? 1.0F : 0.0F"));
        assertTrue(gpu.contains(
                "shader.safeGetUniform(\"FogStart\").set(RenderSystem.getShaderFogStart())"));
        assertTrue(gpu.contains(
                "shader.safeGetUniform(\"FogEnd\").set(RenderSystem.getShaderFogEnd())"));
        assertTrue(gpu.contains(
                "shader.safeGetUniform(\"FogShape\").set(RenderSystem.getShaderFogShape().getIndex())"));
    }

    private static String read(String relative) throws IOException {
        return Files.readString(ROOT.resolve(relative)).replace("\r\n", "\n");
    }

    private static Path findProjectRoot() {
        Path candidate = Path.of("").toAbsolutePath();
        while (candidate != null) {
            if (Files.isDirectory(candidate.resolve(Path.of("src", "client", "java")))) {
                return candidate;
            }
            candidate = candidate.getParent();
        }
        throw new IllegalStateException("RingWorld project root is unavailable");
    }
}
