/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.seibel.distanthorizons.api.DhApi
 *  com.seibel.distanthorizons.api.DhApi$Delayed
 *  com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue
 *  com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeApplyShaderRenderEvent
 *  com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam
 *  com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam
 *  com.seibel.distanthorizons.api.objects.math.DhApiMat4f
 *  com.seibel.distanthorizons.core.api.internal.ClientApi
 *  com.seibel.distanthorizons.core.util.RenderUtil
 *  com.seibel.distanthorizons.core.util.math.DhMat4f
 *  com.seibel.distanthorizons.coreapi.interfaces.dependencyInjection.IBindable
 *  net.fabricmc.loader.api.FabricLoader
 *  net.vulkanmod.vulkan.shader.Uniforms
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 */
package io.github.compat.vmcdh.beryl;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBeforeApplyShaderRenderEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiCancelableEventParam;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiRenderParam;
import com.seibel.distanthorizons.api.objects.math.DhApiMat4f;
import com.seibel.distanthorizons.core.api.internal.ClientApi;
import com.seibel.distanthorizons.core.util.RenderUtil;
import com.seibel.distanthorizons.core.util.math.DhMat4f;
import com.seibel.distanthorizons.coreapi.interfaces.dependencyInjection.IBindable;
import io.github.compat.vmcdh.beryl.BerylState;
import io.github.compat.vmcdh.beryl.BerylUniforms;
import java.util.function.Supplier;
import net.fabricmc.loader.api.FabricLoader;
import net.vulkanmod.vulkan.shader.Uniforms;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BerylIntegration {
    public static final boolean BERYL_LOADED = FabricLoader.getInstance().isModLoaded("beryl");
    static final Logger LOGGER = LoggerFactory.getLogger((String)"vmc_dh_compat/beryl");
    private static boolean failed = false;
    private static boolean settingsOverridden = false;
    private static boolean lodsRenderedThisFrame = false;
    private static final float FAR_FOG_END = 1000000.0f;
    static final float[] DEPTH_PARAMS = new float[4];

    private BerylIntegration() {
    }

    public static void init() {
        DhApi.events.bind(DhApiBeforeApplyShaderRenderEvent.class, new DhApiBeforeApplyShaderRenderEvent() {
            @Override
            public void beforeRender(DhApiCancelableEventParam<DhApiRenderParam> event) {
                if (BerylIntegration.active()) {
                    event.cancelEvent();
                }
            }
        });
        LOGGER.info("Beryl detected; DH LODs will be composited into Beryl's pipeline while its shaders are on");
    }

    public static boolean active() {
        return BERYL_LOADED && !failed && BerylState.shadersOn();
    }

    public static void beforeDhRender() {
        if (!BERYL_LOADED) {
            return;
        }
        lodsRenderedThisFrame = false;
        boolean active = BerylIntegration.active();
        if (active != settingsOverridden) {
            BerylIntegration.override((IDhApiConfigValue<Boolean>)DhApi.Delayed.configs.graphics().fog().enableDhFog(), active, "LODs get Beryl's atmospheric fog");
            settingsOverridden = active;
        }
    }

    private static void override(IDhApiConfigValue<Boolean> value, boolean forceOff, String reason) {
        if (forceOff) {
            value.setValue(false, "VulkanMod / DH Compat: " + reason);
        } else {
            value.clearValue();
        }
    }

    public static void runDhRender(Runnable render) {
        if (!BerylIntegration.active()) {
            render.run();
            return;
        }
        boolean srgbViews = BerylState.srgbViews();
        BerylState.setSrgbViews(false);
        try {
            render.run();
        }
        finally {
            BerylState.setSrgbViews(srgbViews);
        }
    }

    public static void onDefaultUniforms() {
        BerylIntegration.wrapFogEnd();
        BerylUniforms.register();
    }

    @SuppressWarnings("unchecked")
    private static void wrapFogEnd() {
        Supplier<Float> vanilla = (Supplier<Float>) Uniforms.vec1f_uniformMap.get("FogEnd");
        if (vanilla == null) {
            LOGGER.warn("VulkanMod has no FogEnd uniform; Beryl's render-distance fog stays on");
            return;
        }
        Uniforms.vec1f_uniformMap.put("FogEnd", () -> BerylIntegration.active() ? FAR_FOG_END : vanilla.get());
    }

    public static void markLodsRendered() {
        lodsRenderedThisFrame = true;
        if (BerylIntegration.active()) {
            DhMat4f mcProjection = ClientApi.RENDER_STATE.mcProjectionMatrix;
            DhMat4f dhProjection = new DhMat4f();
            RenderUtil.setDhProjectionMatrix((DhApiMat4f)dhProjection, (DhApiMat4f)mcProjection);
            BerylIntegration.DEPTH_PARAMS[0] = dhProjection.m22;
            BerylIntegration.DEPTH_PARAMS[1] = dhProjection.m23;
            BerylIntegration.DEPTH_PARAMS[2] = mcProjection.m22;
            BerylIntegration.DEPTH_PARAMS[3] = mcProjection.m23;
        }
    }

    static boolean lodsRenderedThisFrame() {
        return lodsRenderedThisFrame;
    }

    static void fail(String what, Throwable t) {
        failed = true;
        LOGGER.error("Beryl integration disabled after an error in {}; DH falls back to its own composite", what, t);
    }
}

