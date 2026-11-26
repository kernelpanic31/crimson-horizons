/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.google.gson.JsonArray
 *  com.google.gson.JsonElement
 *  com.google.gson.JsonObject
 *  com.mojang.blaze3d.textures.GpuTexture
 *  com.mojang.blaze3d.vertex.DefaultVertexFormat
 *  com.seibel.distanthorizons.api.DhApi$Delayed
 *  com.seibel.distanthorizons.api.interfaces.render.IDhApiBlazeTextureWrapper
 *  com.seibel.distanthorizons.api.objects.DhApiResult
 *  com.seibel.distanthorizons.common.render.blaze.wrappers.texture.BlazeTextureWrapper
 *  net.vulkanmod.render.engine.VkGpuTexture
 *  net.vulkanmod.vulkan.Renderer
 *  net.vulkanmod.vulkan.VRenderSystem
 *  net.vulkanmod.vulkan.framebuffer.Framebuffer
 *  net.vulkanmod.vulkan.memory.MemoryManager
 *  net.vulkanmod.vulkan.shader.GraphicsPipeline
 *  net.vulkanmod.vulkan.shader.Pipeline
 *  net.vulkanmod.vulkan.shader.Pipeline$Builder
 *  net.vulkanmod.vulkan.shader.PipelineConfig
 *  net.vulkanmod.vulkan.shader.SPIRVUtils$ShaderKind
 *  net.vulkanmod.vulkan.texture.SamplerManager
 *  net.vulkanmod.vulkan.texture.VTextureSelector
 *  net.vulkanmod.vulkan.texture.VulkanImage
 *  org.lwjgl.system.MemoryStack
 *  org.lwjgl.vulkan.VK10
 *  org.lwjgl.vulkan.VkCommandBuffer
 *  org.lwjgl.vulkan.VkImageCopy
 *  org.lwjgl.vulkan.VkImageCopy$Buffer
 */
package io.github.compat.vmcdh.beryl;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.interfaces.render.IDhApiBlazeTextureWrapper;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.common.render.blaze.wrappers.texture.BlazeTextureWrapper;
import io.github.compat.vmcdh.beryl.BerylIntegration;
import io.github.compat.vmcdh.beryl.BerylState;
import io.github.compat.vmcdh.mixin.beryl.RenderingPipelineAccessor;
import net.vulkanmod.render.engine.VkGpuTexture;
import net.vulkanmod.vulkan.Renderer;
import net.vulkanmod.vulkan.VRenderSystem;
import net.vulkanmod.vulkan.framebuffer.Framebuffer;
import net.vulkanmod.vulkan.memory.MemoryManager;
import net.vulkanmod.vulkan.shader.GraphicsPipeline;
import net.vulkanmod.vulkan.shader.Pipeline;
import net.vulkanmod.vulkan.shader.PipelineConfig;
import net.vulkanmod.vulkan.shader.SPIRVUtils;
import net.vulkanmod.vulkan.texture.SamplerManager;
import net.vulkanmod.vulkan.texture.VTextureSelector;
import net.vulkanmod.vulkan.texture.VulkanImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkImageCopy;

public final class BerylLodCompositor {
    private static final int SHADER_READ_ONLY = 5;
    private static final int GL_LEQUAL = 515;
    private static final int GL_TRIANGLES = 4;
    private static final String VERTEX_SRC = "#version 450\nlayout(location = 0) out vec2 texCoord;\nvoid main() {\n    vec2 uv = vec2((gl_VertexIndex << 1) & 2, -(gl_VertexIndex & 2) + 1);\n    gl_Position = vec4(uv * vec2(2, -2) + vec2(-1, +1), 1.0, 1.0);\n    texCoord = uv;\n}\n";
    private static final String FRAGMENT_SRC = "#version 450\nlayout(binding = 0) uniform UBO {\n    vec4 VmcdhDepthParams; // DH m22, m23; Minecraft m22, m23\n};\nlayout(binding = 1) uniform sampler2D Sampler0; // DH color\nlayout(binding = 2) uniform sampler2D Sampler1; // DH depth\nlayout(binding = 3) uniform sampler2D Sampler7; // copy of Beryl's depth\nlayout(location = 0) in vec2 texCoord;\nlayout(location = 0) out vec4 fragColor;\nvoid main() {\n    // Beryl clears depth to 1; anything nearer is its own terrain, sky excepted.\n    if (texture(Sampler7, texCoord).r < 1.0) {\n        discard;\n    }\n    // DH clears its depth to 0 (reverse Z) or 1 (forward Z); LOD pixels are strictly between.\n    float dhDepth = texture(Sampler1, texCoord).r;\n    if (dhDepth <= 0.0 || dhDepth >= 1.0) {\n        discard;\n    }\n    fragColor = vec4(pow(texture(Sampler0, texCoord).rgb, vec3(2.2)) * RANGE, 1.0);\n\n    // Both projections share x/y/w rows and differ only in the depth row:\n    // depth = (m22 * z + m23) / -z, so z = -m23 / (depth + m22).\n    float viewZ = -VmcdhDepthParams.y / (dhDepth + VmcdhDepthParams.x);\n    gl_FragDepth = clamp((VmcdhDepthParams.z * viewZ + VmcdhDepthParams.w) / -viewZ, 0.0, 1.0);\n}\n".replace("RANGE", Float.toString(4.0f));
    private static GraphicsPipeline pipeline;
    private static long sampler;
    private static VulkanImage berylDepthCopy;

    private BerylLodCompositor() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void composite() {
        if (!BerylIntegration.active() || !BerylIntegration.lodsRenderedThisFrame()) {
            return;
        }
        try {
            VulkanImage color = BerylLodCompositor.vulkanImage((DhApiResult<IDhApiBlazeTextureWrapper>)DhApi.Delayed.renderProxy.getDhColorTextureBlazeWrapper());
            VulkanImage depth = BerylLodCompositor.vulkanImage((DhApiResult<IDhApiBlazeTextureWrapper>)DhApi.Delayed.renderProxy.getDhDepthTextureBlazeWrapper());
            if (color == null || depth == null) {
                return;
            }
            if (pipeline == null) {
                pipeline = BerylLodCompositor.createPipeline();
                sampler = SamplerManager.getSampler((boolean)true, (boolean)false, (int)0);
            }
            Framebuffer hdrFramebuffer = RenderingPipelineAccessor.vmcdh$getHdrFramebuffer();
            VulkanImage berylDepth = hdrFramebuffer.getDepthAttachment();
            VulkanImage berylDepthCopy = BerylLodCompositor.depthCopyFor(berylDepth);
            Renderer renderer = Renderer.getInstance();
            VkCommandBuffer commandBuffer = Renderer.getCommandBuffer();
            renderer.endRenderPass(commandBuffer);
            try (MemoryStack stack = MemoryStack.stackPush();){
                color.transitionImageLayout(stack, commandBuffer, 5);
                depth.transitionImageLayout(stack, commandBuffer, 5);
                BerylLodCompositor.copyDepth(stack, commandBuffer, berylDepth, berylDepthCopy);
            }
            renderer.beginRenderPass(RenderingPipelineAccessor.vmcdh$getHdrRenderPass2(), hdrFramebuffer);
            color.setSampler(sampler);
            depth.setSampler(sampler);
            VTextureSelector.bindTexture((int)0, (VulkanImage)color);
            VTextureSelector.bindTexture((int)1, (VulkanImage)depth);
            berylDepthCopy.setSampler(sampler);
            VTextureSelector.bindTexture((int)7, (VulkanImage)berylDepthCopy);
            VRenderSystem.enableDepthTest();
            VRenderSystem.depthFunc((int)515);
            VRenderSystem.depthMask((boolean)true);
            VRenderSystem.disableBlend();
            VRenderSystem.disableCull();
            VRenderSystem.setPrimitiveTopologyGL((int)4);
            boolean srgbViews = BerylState.srgbViews();
            BerylState.setSrgbViews(false);
            try {
                renderer.bindGraphicsPipeline(pipeline);
                renderer.uploadAndBindUBOs((Pipeline)pipeline);
                VK10.vkCmdDraw((VkCommandBuffer)commandBuffer, (int)3, (int)1, (int)0, (int)0);
            }
            finally {
                BerylState.setSrgbViews(srgbViews);
            }
            VRenderSystem.enableCull();
        }
        catch (Throwable t) {
            BerylIntegration.fail("the LOD composite", t);
        }
    }

    private static VulkanImage depthCopyFor(VulkanImage berylDepth) {
        VulkanImage copy = berylDepthCopy;
        if (copy != null && copy.width == berylDepth.width && copy.height == berylDepth.height && copy.format == berylDepth.format) {
            return copy;
        }
        if (copy != null) {
            MemoryManager.getInstance().addToFreeable(copy);
        }
        berylDepthCopy = VulkanImage.builder((int)berylDepth.width, (int)berylDepth.height).setName("vmcdh_beryl_depth_copy").setFormat(berylDepth.format).setUsage(6).setLinearFiltering(false).setClamp(true).createVulkanImage();
        return berylDepthCopy;
    }

    private static void copyDepth(MemoryStack stack, VkCommandBuffer commandBuffer, VulkanImage source, VulkanImage destination) {
        source.transitionImageLayout(stack, commandBuffer, 6);
        destination.transitionImageLayout(stack, commandBuffer, 7);
        VkImageCopy.Buffer region = VkImageCopy.calloc((int)1, (MemoryStack)stack);
        region.srcSubresource().aspectMask(source.aspect).mipLevel(0).baseArrayLayer(0).layerCount(1);
        region.dstSubresource().aspectMask(destination.aspect).mipLevel(0).baseArrayLayer(0).layerCount(1);
        region.extent().set(source.width, source.height, 1);
        VK10.vkCmdCopyImage((VkCommandBuffer)commandBuffer, (long)source.getId(), (int)6, (long)destination.getId(), (int)7, (VkImageCopy.Buffer)region);
        destination.transitionImageLayout(stack, commandBuffer, 5);
        source.transitionImageLayout(stack, commandBuffer, 3);
    }

    private static VulkanImage vulkanImage(DhApiResult<IDhApiBlazeTextureWrapper> result) {
        VulkanImage vulkanImage;
        Object object;
        if (!result.success || !((object = result.payload) instanceof BlazeTextureWrapper)) {
            return null;
        }
        BlazeTextureWrapper wrapper = (BlazeTextureWrapper)object;
        GpuTexture gpuTexture = wrapper.getTexture();
        if (gpuTexture instanceof VkGpuTexture) {
            VkGpuTexture texture = (VkGpuTexture)gpuTexture;
            vulkanImage = texture.getVulkanImage();
        } else {
            vulkanImage = null;
        }
        return vulkanImage;
    }

    private static GraphicsPipeline createPipeline() {
        JsonObject config = new JsonObject();
        config.addProperty("vertex", "vmcdh_lod_composite");
        config.addProperty("fragment", "vmcdh_lod_composite");
        config.add("attributes", (JsonElement)new JsonArray());
        JsonArray samplers = new JsonArray();
        for (String name : new String[]{"Sampler0", "Sampler1", "Sampler7"}) {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", name);
            samplers.add((JsonElement)entry);
        }
        config.add("samplers", (JsonElement)samplers);
        JsonArray ubos = new JsonArray();
        JsonObject ubo = new JsonObject();
        ubo.addProperty("type", "fragment");
        ubo.addProperty("binding", (Number)0);
        JsonArray fields = new JsonArray();
        JsonObject field = new JsonObject();
        field.addProperty("name", "VmcdhDepthParams");
        field.addProperty("type", "float");
        field.addProperty("count", (Number)4);
        fields.add((JsonElement)field);
        ubo.add("fields", (JsonElement)fields);
        ubos.add((JsonElement)ubo);
        config.add("UBOs", (JsonElement)ubos);
        Pipeline.Builder builder = new Pipeline.Builder(DefaultVertexFormat.EMPTY, "vmcdh_lod_composite");
        builder.applyConfig(PipelineConfig.fromJson((String)"vmcdh_lod_composite", (JsonObject)config));
        builder.setShaderSrc(SPIRVUtils.ShaderKind.VERTEX_SHADER, VERTEX_SRC);
        builder.setShaderSrc(SPIRVUtils.ShaderKind.FRAGMENT_SHADER, FRAGMENT_SRC);
        return builder.createGraphicsPipeline();
    }
}

