/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.beryl.render.RenderingPipeline
 *  net.vulkanmod.vulkan.framebuffer.Framebuffer
 *  net.vulkanmod.vulkan.framebuffer.RenderPass
 *  net.vulkanmod.vulkan.util.MappedBuffer
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package io.github.compat.vmcdh.mixin.beryl;

import net.beryl.render.RenderingPipeline;
import net.vulkanmod.vulkan.framebuffer.Framebuffer;
import net.vulkanmod.vulkan.framebuffer.RenderPass;
import net.vulkanmod.vulkan.util.MappedBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value={RenderingPipeline.class}, remap=false)
public interface RenderingPipelineAccessor {
    @Accessor(value="hdrFramebuffer")
    public static Framebuffer vmcdh$getHdrFramebuffer() {
        throw new AssertionError();
    }

    @Accessor(value="hdrRenderPass2")
    public static RenderPass vmcdh$getHdrRenderPass2() {
        throw new AssertionError();
    }

    @Accessor(value="LightColorBuffer")
    public static MappedBuffer vmcdh$getLightColorBuffer() {
        throw new AssertionError();
    }

    @Accessor(value="AmbientLightColorBuffer")
    public static MappedBuffer vmcdh$getAmbientLightColorBuffer() {
        throw new AssertionError();
    }

    @Accessor(value="LightIntensity")
    public static float vmcdh$getLightIntensity() {
        throw new AssertionError();
    }

    @Accessor(value="LightVisibility")
    public static float vmcdh$getLightVisibility() {
        throw new AssertionError();
    }

    @Accessor(value="AmbientLightFactor")
    public static float vmcdh$getAmbientLightFactor() {
        throw new AssertionError();
    }

    @Accessor(value="MinAmbientLight")
    public static float vmcdh$getMinAmbientLight() {
        throw new AssertionError();
    }

    @Accessor(value="FogFactor")
    public static float vmcdh$getFogFactor() {
        throw new AssertionError();
    }
}

