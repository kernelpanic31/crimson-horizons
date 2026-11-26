/*
 * Decompiled with CFR 0.152.
 */
package io.github.compat.vmcdh.beryl;

import io.github.compat.vmcdh.beryl.BerylIntegration;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class BerylWaterPatch {
    private static final String INCLUDE = "#include \"materials/water.glsl\"";
    private static final String WATER_GLSL = "/assets/beryl/shaders/materials/water.glsl";
    private static final String SSR_CALL = "reflectedColor = ssr(fragPos, vReflectionInVS, skyColor);";
    private static final String FADED_SSR_CALL = "reflectedColor = mix(ssr(fragPos, vReflectionInVS, skyColor), skyColor, smoothstep(0.75 * FogStart, FogStart, vertexDistance));";

    private BerylWaterPatch() {
    }

    /*
     * Enabled aggressive block sorting
     * Enabled unnecessary exception pruning
     * Enabled aggressive exception aggregation
     */
    public static String patch(String path, String file, String src) {
        String water;
        if (!file.equals("translucent.fsh")) return src;
        if (!path.contains("/assets/beryl/")) return src;
        if (!src.contains(INCLUDE)) {
            return src;
        }
        try (InputStream in = BerylWaterPatch.class.getResourceAsStream(WATER_GLSL);){
            if (in == null) {
                String string = BerylWaterPatch.warn("can't find /assets/beryl/shaders/materials/water.glsl", src);
                return string;
            }
            water = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            return BerylWaterPatch.warn("can't read /assets/beryl/shaders/materials/water.glsl", src);
        }
        if (water.contains(SSR_CALL)) return src.replace(INCLUDE, water.replace(SSR_CALL, FADED_SSR_CALL));
        return BerylWaterPatch.warn("water.glsl's SSR call didn't match", src);
    }

    private static String warn(String why, String src) {
        BerylIntegration.LOGGER.warn("Beryl water reflections keep their hard edge at render distance ({})", (Object)why);
        return src;
    }
}

