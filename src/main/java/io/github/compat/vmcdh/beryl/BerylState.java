/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.beryl.render.RenderingPipeline
 */
package io.github.compat.vmcdh.beryl;

import net.beryl.render.RenderingPipeline;

final class BerylState {
    private BerylState() {
    }

    static boolean shadersOn() {
        return RenderingPipeline.isUsingShaderPipeline();
    }

    static boolean srgbViews() {
        return RenderingPipeline.useSrgbColors();
    }

    static void setSrgbViews(boolean on) {
        RenderingPipeline.setSrgbColors((boolean)on);
    }
}

