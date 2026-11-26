/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.beryl.render.RenderingPipeline
 *  net.vulkanmod.vulkan.shader.Uniforms
 *  net.vulkanmod.vulkan.util.MappedBuffer
 *  org.joml.Vector3f
 */
package io.github.compat.vmcdh.beryl;

import io.github.compat.vmcdh.beryl.BerylIntegration;
import io.github.compat.vmcdh.mixin.beryl.RenderingPipelineAccessor;
import net.beryl.render.RenderingPipeline;
import net.vulkanmod.vulkan.shader.Uniforms;
import net.vulkanmod.vulkan.util.MappedBuffer;
import org.joml.Vector3f;

final class BerylUniforms {
    static final float ENCODE_RANGE = 4.0f;
    private static final MappedBuffer LIGHT_DIR_WS = new MappedBuffer(12);
    private static final MappedBuffer LIGHT_PARAMS = new MappedBuffer(16);
    private static final MappedBuffer AMBIENT_PARAMS = new MappedBuffer(16);
    private static final MappedBuffer DEPTH_PARAMS = new MappedBuffer(16);

    private BerylUniforms() {
    }

    static void register() {
        Uniforms.vec3f_uniformMap.put("VmcdhLightColor", RenderingPipelineAccessor::vmcdh$getLightColorBuffer);
        Uniforms.vec3f_uniformMap.put("VmcdhAmbientLight", RenderingPipelineAccessor::vmcdh$getAmbientLightColorBuffer);
        Uniforms.vec4f_uniformMap.put("VmcdhSkyColor", RenderingPipeline::getSkyColorBuffer);
        Uniforms.vec3f_uniformMap.put("VmcdhLightDirWS", () -> {
            Vector3f dir = RenderingPipeline.lightDirWS;
            LIGHT_DIR_WS.putFloat(0, dir.x);
            LIGHT_DIR_WS.putFloat(4, dir.y);
            LIGHT_DIR_WS.putFloat(8, dir.z);
            return LIGHT_DIR_WS;
        });
        Uniforms.vec4f_uniformMap.put("VmcdhLightParams", () -> {
            LIGHT_PARAMS.putFloat(0, RenderingPipelineAccessor.vmcdh$getLightIntensity());
            LIGHT_PARAMS.putFloat(4, RenderingPipelineAccessor.vmcdh$getLightVisibility());
            LIGHT_PARAMS.putFloat(8, RenderingPipeline.NightMultiplier);
            LIGHT_PARAMS.putFloat(12, RenderingPipelineAccessor.vmcdh$getFogFactor());
            return LIGHT_PARAMS;
        });
        Uniforms.vec4f_uniformMap.put("VmcdhDepthParams", () -> {
            for (int i = 0; i < 4; ++i) {
                DEPTH_PARAMS.putFloat(i * 4, BerylIntegration.DEPTH_PARAMS[i]);
            }
            return DEPTH_PARAMS;
        });
        Uniforms.vec4f_uniformMap.put("VmcdhAmbientParams", () -> {
            AMBIENT_PARAMS.putFloat(0, RenderingPipelineAccessor.vmcdh$getAmbientLightFactor());
            AMBIENT_PARAMS.putFloat(4, RenderingPipelineAccessor.vmcdh$getMinAmbientLight());
            AMBIENT_PARAMS.putFloat(8, BerylIntegration.active() ? 1.0f : 0.0f);
            AMBIENT_PARAMS.putFloat(12, 4.0f);
            return AMBIENT_PARAMS;
        });
    }
}

