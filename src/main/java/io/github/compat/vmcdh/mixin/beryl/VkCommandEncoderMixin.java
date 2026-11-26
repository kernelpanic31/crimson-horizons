/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.mojang.blaze3d.pipeline.RenderPipeline
 *  net.beryl.render.RenderingPipeline
 *  net.minecraft.client.Minecraft
 *  net.vulkanmod.interfaces.shader.ExtendedRenderPipeline
 *  net.vulkanmod.render.engine.VkCommandEncoder
 *  net.vulkanmod.render.engine.VkGpuTexture
 *  net.vulkanmod.render.engine.VkRenderPass
 *  net.vulkanmod.vulkan.shader.GraphicsPipeline
 *  net.vulkanmod.vulkan.shader.descriptor.ImageDescriptor
 *  net.vulkanmod.vulkan.texture.VTextureSelector
 *  net.vulkanmod.vulkan.texture.VulkanImage
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package io.github.compat.vmcdh.mixin.beryl;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import io.github.compat.vmcdh.mixin.beryl.VkRenderPassAccessor;
import net.beryl.render.RenderingPipeline;
import net.minecraft.client.Minecraft;
import net.vulkanmod.interfaces.shader.ExtendedRenderPipeline;
import net.vulkanmod.render.engine.VkCommandEncoder;
import net.vulkanmod.render.engine.VkGpuTexture;
import net.vulkanmod.render.engine.VkRenderPass;
import net.vulkanmod.vulkan.shader.GraphicsPipeline;
import net.vulkanmod.vulkan.shader.descriptor.ImageDescriptor;
import net.vulkanmod.vulkan.texture.VTextureSelector;
import net.vulkanmod.vulkan.texture.VulkanImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={VkCommandEncoder.class}, remap=false)
public class VkCommandEncoderMixin {
    @Inject(method={"setupUniforms"}, at={@At(value="TAIL")})
    private void vmcdh$bindMissingOverlay(VkRenderPass renderPass, CallbackInfo ci) {
        if (!RenderingPipeline.isUsingShaderPipeline()) {
            return;
        }
        VkRenderPassAccessor pass = (VkRenderPassAccessor)renderPass;
        if (pass.vmcdh$getSamplers().containsKey("Sampler1")) {
            return;
        }
        GraphicsPipeline pipeline = ExtendedRenderPipeline.of((RenderPipeline)pass.vmcdh$getPipeline()).getPipeline();
        for (ImageDescriptor descriptor : pipeline.getImageDescriptors()) {
            if (!"Sampler1".equals(descriptor.name)) continue;
            VkGpuTexture overlay = (VkGpuTexture)Minecraft.getInstance().gameRenderer.overlayTexture().getTextureView().texture();
            VTextureSelector.bindTexture((int)1, (VulkanImage)overlay.getVulkanImage());
            return;
        }
    }
}

