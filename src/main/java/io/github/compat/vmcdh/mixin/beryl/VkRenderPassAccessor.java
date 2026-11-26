/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderPipeline
 *  net.vulkanmod.render.engine.VkRenderPass
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.gen.Accessor
 */
package io.github.compat.vmcdh.mixin.beryl;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.HashMap;
import net.vulkanmod.render.engine.VkRenderPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value={VkRenderPass.class}, remap=false)
public interface VkRenderPassAccessor {
    @Accessor(value="pipeline")
    public RenderPipeline vmcdh$getPipeline();

    @Accessor(value="samplers")
    public HashMap<String, ?> vmcdh$getSamplers();
}

