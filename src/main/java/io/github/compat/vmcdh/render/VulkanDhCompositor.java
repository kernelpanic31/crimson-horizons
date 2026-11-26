package io.github.compat.vmcdh.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.seibel.distanthorizons.api.enums.config.EDhApiMcRenderingFadeMode;
import com.seibel.distanthorizons.api.enums.rendering.EDhApiRenderPass;
import com.seibel.distanthorizons.api.objects.math.DhApiMat4f;
import com.seibel.distanthorizons.common.render.blaze.BlazeDhMetaRenderer;
import com.seibel.distanthorizons.core.config.Config;
import com.seibel.distanthorizons.core.render.RenderParams;
import com.seibel.distanthorizons.core.util.RenderUtil;
import com.seibel.distanthorizons.core.util.math.DhMat4f;
import io.github.compat.vmcdh.beryl.BerylIntegration;
import java.lang.reflect.Field;
import net.vulkanmod.render.engine.VkGpuTexture;
import net.vulkanmod.vulkan.Renderer;
import net.vulkanmod.vulkan.VRenderSystem;
import net.vulkanmod.vulkan.Vulkan;
import net.vulkanmod.vulkan.framebuffer.Framebuffer;
import net.vulkanmod.vulkan.framebuffer.RenderPass;
import net.vulkanmod.vulkan.shader.GraphicsPipeline;
import net.vulkanmod.vulkan.shader.Pipeline;
import net.vulkanmod.vulkan.shader.PipelineConfig;
import net.vulkanmod.vulkan.shader.PipelineState;
import net.vulkanmod.vulkan.shader.SPIRVUtils;
import net.vulkanmod.vulkan.shader.Uniforms;
import net.vulkanmod.vulkan.texture.SamplerManager;
import net.vulkanmod.vulkan.texture.VTextureSelector;
import net.vulkanmod.vulkan.texture.VulkanImage;
import net.vulkanmod.vulkan.util.MappedBuffer;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class VulkanDhCompositor {
    private static final Logger LOGGER = LoggerFactory.getLogger("vmc_dh_compat/compositor");

    private static final int GL_ALWAYS = 519;
    private static final int GL_TRIANGLES = 4;
    private static final int GL_FILL = 6914;

    private static final int VK_LAYOUT_COLOR_ATTACHMENT = 2;
    private static final int VK_LAYOUT_DEPTH_STENCIL_ATTACHMENT = 3;
    private static final int VK_LAYOUT_SHADER_READ_ONLY = 5;
    private static final int VK_FORMAT_R32_SFLOAT = 100;
    private static final int VK_ATTACHMENT_LOAD_OP_DONT_CARE = 2;
    private static final int VK_ATTACHMENT_STORE_OP_STORE = 0;
    private static final int VK_IMAGE_ASPECT_DEPTH_BIT = 2;
    private static final int VK_IMAGE_ASPECT_STENCIL_BIT = 4;

    private static final String FULLSCREEN_VERT = """
            #version 450
            layout(location = 0) out vec2 texCoord;
            void main() {
                vec2 uv = vec2((gl_VertexIndex << 1) & 2, -(gl_VertexIndex & 2) + 1);
                gl_Position = vec4(uv * vec2(2, -2) + vec2(-1, +1), 1.0, 1.0);
                texCoord = uv;
            }
            """;

    private static final String PHASE1_FRAG = """
            #version 450
            layout(binding = 0) uniform UBO {
                vec4 VmcdhCompositeDepthParams;
                int VmcdhIsNoneMode;
            };
            layout(binding = 1) uniform sampler2D Sampler0;
            layout(binding = 2) uniform sampler2D Sampler1;
            layout(location = 0) in vec2 texCoord;
            layout(location = 0) out vec4 fragColor;

            void main() {
                float dhDepth = texture(Sampler1, texCoord).r;
                if (dhDepth >= 1.0) {
                    discard;
                }
                vec4 dhColor = texture(Sampler0, texCoord);
                fragColor = vec4(dhColor.rgb, 1.0);
                if (VmcdhIsNoneMode != 0) {
                    float denom = min(dhDepth + VmcdhCompositeDepthParams.x, -1e-7);
                    float viewZ = -VmcdhCompositeDepthParams.y / denom;
                    float biasedZ = viewZ * 1.002 - 0.05;
                    float mcDepth = (VmcdhCompositeDepthParams.z * biasedZ + VmcdhCompositeDepthParams.w) / -biasedZ;
                    gl_FragDepth = clamp(mcDepth, 0.0, 0.999999);
                } else {
                    gl_FragDepth = 1.0;
                }
            }
            """;

    private static final String COPY_COLOR_FRAG = """
            #version 450
            layout(binding = 0) uniform sampler2D Sampler0;
            layout(location = 0) in vec2 texCoord;
            layout(location = 0) out vec4 fragColor;
            void main() {
                fragColor = texture(Sampler0, texCoord);
            }
            """;

    private static final String COPY_DEPTH_FRAG = """
            #version 450
            layout(binding = 0) uniform sampler2D Sampler0;
            layout(location = 0) in vec2 texCoord;
            layout(location = 0) out vec4 fragColor;
            void main() {
                fragColor = vec4(texture(Sampler0, texCoord).r, 0.0, 0.0, 1.0);
            }
            """;

    private static final String FADE_FRAG = """
            #version 450
            layout(binding = 0) uniform UBO {
                mat4 VmcdhDhInvMvmProj;
                mat4 VmcdhMcInvMvmProj;
                vec4 VmcdhCompositeDepthParams;
                vec4 VmcdhFadeParams;
                int VmcdhFadeFlags;
            };
            layout(binding = 1) uniform sampler2D Sampler0;
            layout(binding = 2) uniform sampler2D Sampler1;
            layout(binding = 3) uniform sampler2D Sampler2;
            layout(binding = 4) uniform sampler2D Sampler3;
            layout(location = 0) in vec2 texCoord;
            layout(location = 0) out vec4 fragColor;

            float remapDhDepthBiased(float dhDepth) {
                float denom = min(dhDepth + VmcdhCompositeDepthParams.x, -1e-7);
                float viewZ = -VmcdhCompositeDepthParams.y / denom;
                float biasedZ = viewZ * 1.002 - 0.05;
                float mcDepth = (VmcdhCompositeDepthParams.z * biasedZ + VmcdhCompositeDepthParams.w) / -biasedZ;
                return clamp(mcDepth, 0.0, 0.999999);
            }

            void main() {
                vec4 combinedMcDhColor = texture(Sampler2, texCoord);
                vec4 dhColor = texture(Sampler0, texCoord);
                float dhDepth = texture(Sampler1, texCoord).r;
                float mcDepth = texture(Sampler3, texCoord).r;

                bool onlyRenderLods = (VmcdhFadeFlags & 1) != 0;
                bool writeLodDepth = (VmcdhFadeFlags & 2) != 0;

                if (onlyRenderLods) {
                    if (dhDepth < 1.0) {
                        fragColor = vec4(dhColor.rgb, 1.0);
                        gl_FragDepth = writeLodDepth ? remapDhDepthBiased(dhDepth) : mcDepth;
                    } else {
                        fragColor = combinedMcDhColor;
                        gl_FragDepth = mcDepth;
                    }
                    return;
                }

                if (dhDepth >= 1.0 || dhColor.a <= 0.0) {
                    fragColor = combinedMcDhColor;
                    gl_FragDepth = mcDepth;
                    return;
                }

                vec4 dhNdc = vec4(texCoord.x * 2.0 - 1.0, (1.0 - texCoord.y) * 2.0 - 1.0, dhDepth, 1.0);
                vec4 dhWorldPos4 = VmcdhDhInvMvmProj * dhNdc;
                vec3 dhWorldPos = dhWorldPos4.xyz / dhWorldPos4.w;

                if (dhWorldPos.y > VmcdhFadeParams.z) {
                    fragColor = combinedMcDhColor;
                    gl_FragDepth = mcDepth;
                    return;
                }

                if (mcDepth < 1.0) {
                    vec4 mcNdc = vec4(texCoord.x * 2.0 - 1.0, (1.0 - texCoord.y) * 2.0 - 1.0, mcDepth, 1.0);
                    vec4 mcWorldPos4 = VmcdhMcInvMvmProj * mcNdc;
                    vec3 mcWorldPos = mcWorldPos4.xyz / mcWorldPos4.w;
                    float mcDist = length(mcWorldPos);
                    float fadeStep = smoothstep(VmcdhFadeParams.x, VmcdhFadeParams.y, mcDist);
                    fragColor = vec4(mix(combinedMcDhColor.rgb, dhColor.rgb, fadeStep), 1.0);
                    gl_FragDepth = mcDepth;
                } else {
                    fragColor = combinedMcDhColor;
                    gl_FragDepth = writeLodDepth ? remapDhDepthBiased(dhDepth) : mcDepth;
                }
            }
            """;

    private static final MappedBuffer DEPTH_PARAMS_BUF = new MappedBuffer(16);
    private static final MappedBuffer DH_INV_MVM_PROJ_BUF = new MappedBuffer(64);
    private static final MappedBuffer MC_INV_MVM_PROJ_BUF = new MappedBuffer(64);
    private static final MappedBuffer FADE_PARAMS_BUF = new MappedBuffer(16);
    private static int isNoneModeVal = 0;
    private static int fadeFlagsVal = 0;

    private static boolean initialized = false;
    private static boolean failed = false;
    private static long nearestSampler = 0L;

    private static GraphicsPipeline phase1Pipeline;
    private static GraphicsPipeline copyColorPipeline;
    private static GraphicsPipeline copyDepthPipeline;
    private static GraphicsPipeline fadePipeline;

    private static Framebuffer copyColorFb;
    private static RenderPass copyColorRp;
    private static Framebuffer copyDepthFb;
    private static RenderPass copyDepthRp;
    private static int copyWidth = 0;
    private static int copyHeight = 0;
    private static int copyColorFormat = 0;

    private static final Field IMAGE_ID_FIELD;
    private static final Field IMAGE_VIEW_FIELD;
    private static long depthOnlyView = 0L;
    private static long lastDepthImageId = 0L;

    static {
        Field idF = null;
        Field viewF = null;
        try {
            idF = VulkanImage.class.getDeclaredField("id");
            idF.setAccessible(true);
            viewF = VulkanImage.class.getDeclaredField("mainImageView");
            viewF.setAccessible(true);
        } catch (Throwable t) {
            LOGGER.warn("Unable to reflect VulkanImage fields; combined D+S depth sampling may be limited", t);
        }
        IMAGE_ID_FIELD = idF;
        IMAGE_VIEW_FIELD = viewF;
    }

    private VulkanDhCompositor() {
    }

    private static boolean ensureInitialized() {
        if (initialized) {
            return !failed;
        }
        initialized = true;
        try {
            registerUniforms();
            nearestSampler = SamplerManager.getSampler(true, false, 0);
            phase1Pipeline = createPhase1Pipeline();
            copyColorPipeline = createCopyPipeline("vmcdh_copy_color", COPY_COLOR_FRAG);
            copyDepthPipeline = createCopyPipeline("vmcdh_copy_depth", COPY_DEPTH_FRAG);
            fadePipeline = createFadePipeline();
            LOGGER.info("VulkanDhCompositor initialized (depth-remapped Phase 1 + safe Vanilla Fade)");
            return true;
        } catch (Throwable t) {
            failed = true;
            LOGGER.error("Failed to initialize VulkanDhCompositor; falling back to DH Blaze renderer", t);
            return false;
        }
    }

    private static void registerUniforms() {
        Uniforms.vec4f_uniformMap.put("VmcdhCompositeDepthParams", () -> DEPTH_PARAMS_BUF);
        Uniforms.vec1i_uniformMap.put("VmcdhIsNoneMode", () -> isNoneModeVal);
        Uniforms.mat4f_uniformMap.put("VmcdhDhInvMvmProj", () -> DH_INV_MVM_PROJ_BUF);
        Uniforms.mat4f_uniformMap.put("VmcdhMcInvMvmProj", () -> MC_INV_MVM_PROJ_BUF);
        Uniforms.vec4f_uniformMap.put("VmcdhFadeParams", () -> FADE_PARAMS_BUF);
        Uniforms.vec1i_uniformMap.put("VmcdhFadeFlags", () -> fadeFlagsVal);
    }

    private static GraphicsPipeline createPhase1Pipeline() {
        JsonObject config = new JsonObject();
        config.addProperty("vertex", "vmcdh_phase1");
        config.addProperty("fragment", "vmcdh_phase1");
        config.add("attributes", new JsonArray());
        config.add("samplers", samplersArray("Sampler0", "Sampler1"));

        JsonArray fields = new JsonArray();
        fields.add(uboField("VmcdhCompositeDepthParams", "float", 4));
        fields.add(uboField("VmcdhIsNoneMode", "int", 1));
        config.add("UBOs", singleUboArray("fragment", 0, fields));

        Pipeline.Builder builder = new Pipeline.Builder(DefaultVertexFormat.EMPTY, "vmcdh_phase1");
        builder.applyConfig(PipelineConfig.fromJson("vmcdh_phase1", config));
        builder.setShaderSrc(SPIRVUtils.ShaderKind.VERTEX_SHADER, FULLSCREEN_VERT);
        builder.setShaderSrc(SPIRVUtils.ShaderKind.FRAGMENT_SHADER, PHASE1_FRAG);
        return builder.createGraphicsPipeline();
    }

    private static GraphicsPipeline createCopyPipeline(String name, String fragSrc) {
        JsonObject config = new JsonObject();
        config.addProperty("vertex", name);
        config.addProperty("fragment", name);
        config.add("attributes", new JsonArray());
        config.add("samplers", samplersArray("Sampler0"));
        config.add("UBOs", new JsonArray());

        Pipeline.Builder builder = new Pipeline.Builder(DefaultVertexFormat.EMPTY, name);
        builder.applyConfig(PipelineConfig.fromJson(name, config));
        builder.setShaderSrc(SPIRVUtils.ShaderKind.VERTEX_SHADER, FULLSCREEN_VERT);
        builder.setShaderSrc(SPIRVUtils.ShaderKind.FRAGMENT_SHADER, fragSrc);
        return builder.createGraphicsPipeline();
    }

    private static GraphicsPipeline createFadePipeline() {
        JsonObject config = new JsonObject();
        config.addProperty("vertex", "vmcdh_fade");
        config.addProperty("fragment", "vmcdh_fade");
        config.add("attributes", new JsonArray());
        config.add("samplers", samplersArray("Sampler0", "Sampler1", "Sampler2", "Sampler3"));

        JsonArray fields = new JsonArray();
        fields.add(uboField("VmcdhDhInvMvmProj", "matrix4x4", 1));
        fields.add(uboField("VmcdhMcInvMvmProj", "matrix4x4", 1));
        fields.add(uboField("VmcdhCompositeDepthParams", "float", 4));
        fields.add(uboField("VmcdhFadeParams", "float", 4));
        fields.add(uboField("VmcdhFadeFlags", "int", 1));
        config.add("UBOs", singleUboArray("fragment", 0, fields));

        Pipeline.Builder builder = new Pipeline.Builder(DefaultVertexFormat.EMPTY, "vmcdh_fade");
        builder.applyConfig(PipelineConfig.fromJson("vmcdh_fade", config));
        builder.setShaderSrc(SPIRVUtils.ShaderKind.VERTEX_SHADER, FULLSCREEN_VERT);
        builder.setShaderSrc(SPIRVUtils.ShaderKind.FRAGMENT_SHADER, FADE_FRAG);
        return builder.createGraphicsPipeline();
    }

    private static JsonArray samplersArray(String... names) {
        JsonArray samplers = new JsonArray();
        for (String name : names) {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", name);
            samplers.add(entry);
        }
        return samplers;
    }

    private static JsonObject uboField(String name, String type, int count) {
        JsonObject field = new JsonObject();
        field.addProperty("name", name);
        field.addProperty("type", type);
        field.addProperty("count", count);
        return field;
    }

    private static JsonArray singleUboArray(String type, int binding, JsonArray fields) {
        JsonArray ubos = new JsonArray();
        JsonObject ubo = new JsonObject();
        ubo.addProperty("type", type);
        ubo.addProperty("binding", binding);
        ubo.add("fields", fields);
        ubos.add(ubo);
        return ubos;
    }

    public static boolean compositePhase1(RenderParams renderParams) {
        if (BerylIntegration.active()) {
            return false;
        }
        if (!ensureInitialized()) {
            return false;
        }

        BlazeDhMetaRenderer meta = BlazeDhMetaRenderer.INSTANCE;
        if (meta.dhColorTextureWrapper.isEmpty() || meta.dhDepthTextureWrapper.isEmpty()) {
            return true;
        }
        VulkanImage dhColor = extractVulkanImage(meta.dhColorTextureWrapper.getTexture());
        VulkanImage dhDepth = extractVulkanImage(meta.dhDepthTextureWrapper.getTexture());
        if (dhColor == null || dhDepth == null) {
            return false;
        }

        Framebuffer mainFb = Renderer.getInstance().getMainPass().getMainFramebuffer();
        if (mainFb == null || mainFb.getWidth() <= 0 || mainFb.getHeight() <= 0) {
            return true;
        }

        updateDepthParams(renderParams);
        EDhApiMcRenderingFadeMode fadeMode = Config.Client.Advanced.Graphics.Quality.vanillaFadeMode.get();
        boolean lodOnly = Config.Client.Advanced.Debugging.lodOnlyMode.get();
        isNoneModeVal = (fadeMode == EDhApiMcRenderingFadeMode.NONE && !lodOnly) ? 1 : 0;

        SavedRenderState saved = SavedRenderState.capture();
        try {
            Renderer renderer = Renderer.getInstance();
            renderer.endRenderPass();

            VkCommandBuffer cmd = Renderer.getCommandBuffer();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                dhColor.transitionImageLayout(stack, cmd, VK_LAYOUT_SHADER_READ_ONLY);
                dhDepth.transitionImageLayout(stack, cmd, VK_LAYOUT_SHADER_READ_ONLY);
            }

            renderer.getMainPass().rebindMainTarget();

            dhColor.setSampler(nearestSampler);
            dhDepth.setSampler(nearestSampler);
            VTextureSelector.bindTexture(0, dhColor);
            VTextureSelector.bindTexture(1, dhDepth);

            setupFullscreenState(true, true, GL_ALWAYS);

            renderer.bindGraphicsPipeline(phase1Pipeline);
            renderer.uploadAndBindUBOs(phase1Pipeline);
            VK10.vkCmdDraw(Renderer.getCommandBuffer(), 3, 1, 0, 0);
            return true;
        } catch (Throwable t) {
            LOGGER.error("Error in VulkanDhCompositor.compositePhase1", t);
            return false;
        } finally {
            saved.restore();
        }
    }

    public static boolean renderVanillaFade(RenderParams renderParams) {
        if (BerylIntegration.active()) {
            return true;
        }
        if (!ensureInitialized()) {
            return false;
        }

        BlazeDhMetaRenderer meta = BlazeDhMetaRenderer.INSTANCE;
        if (meta.dhColorTextureWrapper.isEmpty() || meta.dhDepthTextureWrapper.isEmpty()) {
            return true;
        }
        VulkanImage dhColor = extractVulkanImage(meta.dhColorTextureWrapper.getTexture());
        VulkanImage dhDepth = extractVulkanImage(meta.dhDepthTextureWrapper.getTexture());
        if (dhColor == null || dhDepth == null) {
            return false;
        }

        Framebuffer mainFb = Renderer.getInstance().getMainPass().getMainFramebuffer();
        if (mainFb == null || mainFb.getWidth() <= 0 || mainFb.getHeight() <= 0) {
            return true;
        }
        VulkanImage mcColor = mainFb.getColorAttachment();
        VulkanImage mcDepth = mainFb.getDepthAttachment();
        if (mcColor == null || mcDepth == null) {
            return false;
        }

        ensureCopyTargets(mainFb.getWidth(), mainFb.getHeight(), mainFb.getFormat());

        updateDepthParams(renderParams);
        writeMatrix(renderParams.dhInverseMvmProjectionMatrix, DH_INV_MVM_PROJ_BUF);

        DhMat4f mcInvMvmProj = new DhMat4f(renderParams.mcProjectionMatrix);
        mcInvMvmProj.multiply(renderParams.mcModelViewMatrix);
        mcInvMvmProj.invert();
        writeMatrix(mcInvMvmProj, MC_INV_MVM_PROJ_BUF);

        float dhNearClip = RenderUtil.getNearClipPlaneInBlocks() + 16.0f;
        FADE_PARAMS_BUF.putFloat(0, dhNearClip * 1.5f);
        FADE_PARAMS_BUF.putFloat(4, dhNearClip * 1.9f);
        FADE_PARAMS_BUF.putFloat(8, (float) renderParams.clientLevelWrapper.getMaxHeight());
        FADE_PARAMS_BUF.putFloat(12, 0.0f);

        boolean lodOnly = Config.Client.Advanced.Debugging.lodOnlyMode.get();
        boolean isFinalPass = renderParams.renderPass == EDhApiRenderPass.TRANSPARENT;
        fadeFlagsVal = (lodOnly ? 1 : 0) | (isFinalPass ? 2 : 0);

        SavedRenderState saved = SavedRenderState.capture();
        long originalDepthView = 0L;
        boolean swappedDepthView = false;
        try {
            Renderer renderer = Renderer.getInstance();
            renderer.endRenderPass();

            VkCommandBuffer cmd = Renderer.getCommandBuffer();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                mcColor.transitionImageLayout(stack, cmd, VK_LAYOUT_SHADER_READ_ONLY);
                mcDepth.transitionImageLayout(stack, cmd, VK_LAYOUT_SHADER_READ_ONLY);
                dhColor.transitionImageLayout(stack, cmd, VK_LAYOUT_SHADER_READ_ONLY);
                dhDepth.transitionImageLayout(stack, cmd, VK_LAYOUT_SHADER_READ_ONLY);
            }

            // Copy MC color to offscreen copy target
            setupFullscreenState(false, false, GL_ALWAYS);
            mcColor.setSampler(nearestSampler);
            VTextureSelector.bindTexture(0, mcColor);
            renderer.beginRenderPass(copyColorRp, copyColorFb);
            renderer.bindGraphicsPipeline(copyColorPipeline);
            renderer.uploadAndBindUBOs(copyColorPipeline);
            VK10.vkCmdDraw(Renderer.getCommandBuffer(), 3, 1, 0, 0);
            renderer.endRenderPass();

            // Copy MC depth (using depth-only view if combined D+S) to R32F offscreen target
            if ((mcDepth.aspect & VK_IMAGE_ASPECT_STENCIL_BIT) != 0 && IMAGE_ID_FIELD != null && IMAGE_VIEW_FIELD != null) {
                long depthView = getOrCreateDepthOnlyView(mcDepth);
                if (depthView != 0L) {
                    originalDepthView = IMAGE_VIEW_FIELD.getLong(mcDepth);
                    IMAGE_VIEW_FIELD.setLong(mcDepth, depthView);
                    swappedDepthView = true;
                }
            }
            mcDepth.setSampler(nearestSampler);
            VTextureSelector.bindTexture(0, mcDepth);
            renderer.beginRenderPass(copyDepthRp, copyDepthFb);
            renderer.bindGraphicsPipeline(copyDepthPipeline);
            renderer.uploadAndBindUBOs(copyDepthPipeline);
            VK10.vkCmdDraw(Renderer.getCommandBuffer(), 3, 1, 0, 0);
            renderer.endRenderPass();

            if (swappedDepthView) {
                IMAGE_VIEW_FIELD.setLong(mcDepth, originalDepthView);
                swappedDepthView = false;
            }

            // Transition MC attachments back before rebinding MainTarget
            cmd = Renderer.getCommandBuffer();
            try (MemoryStack stack = MemoryStack.stackPush()) {
                mcColor.transitionImageLayout(stack, cmd, VK_LAYOUT_COLOR_ATTACHMENT);
                mcDepth.transitionImageLayout(stack, cmd, VK_LAYOUT_DEPTH_STENCIL_ATTACHMENT);
            }

            renderer.getMainPass().rebindMainTarget();

            VulkanImage mcColorCopy = copyColorFb.getColorAttachment();
            VulkanImage mcDepthCopy = copyDepthFb.getColorAttachment();

            dhColor.setSampler(nearestSampler);
            dhDepth.setSampler(nearestSampler);
            mcColorCopy.setSampler(nearestSampler);
            mcDepthCopy.setSampler(nearestSampler);

            VTextureSelector.bindTexture(0, dhColor);
            VTextureSelector.bindTexture(1, dhDepth);
            VTextureSelector.bindTexture(2, mcColorCopy);
            VTextureSelector.bindTexture(3, mcDepthCopy);

            setupFullscreenState(isFinalPass, isFinalPass, GL_ALWAYS);

            renderer.bindGraphicsPipeline(fadePipeline);
            renderer.uploadAndBindUBOs(fadePipeline);
            VK10.vkCmdDraw(Renderer.getCommandBuffer(), 3, 1, 0, 0);
            return true;
        } catch (Throwable t) {
            if (swappedDepthView && IMAGE_VIEW_FIELD != null) {
                try {
                    IMAGE_VIEW_FIELD.setLong(mcDepth, originalDepthView);
                } catch (Throwable ignored) {
                }
            }
            LOGGER.error("Error in VulkanDhCompositor.renderVanillaFade", t);
            return false;
        } finally {
            saved.restore();
        }
    }

    private static void ensureCopyTargets(int width, int height, int colorFormat) {
        if (copyColorFb != null && copyWidth == width && copyHeight == height && copyColorFormat == colorFormat) {
            return;
        }
        if (copyColorRp != null) {
            copyColorRp.cleanUp();
            copyColorRp = null;
        }
        if (copyColorFb != null) {
            copyColorFb.cleanUp();
            copyColorFb = null;
        }
        if (copyDepthRp != null) {
            copyDepthRp.cleanUp();
            copyDepthRp = null;
        }
        if (copyDepthFb != null) {
            copyDepthFb.cleanUp();
            copyDepthFb = null;
        }

        copyColorFb = Framebuffer.builder(width, height, 1, false)
                .setFormat(colorFormat)
                .setLinearFiltering(false)
                .build();
        RenderPass.Builder colorRpBuilder = RenderPass.builder(copyColorFb);
        colorRpBuilder.getColorAttachmentInfo()
                .setOps(VK_ATTACHMENT_LOAD_OP_DONT_CARE, VK_ATTACHMENT_STORE_OP_STORE)
                .setFinalLayout(VK_LAYOUT_SHADER_READ_ONLY);
        copyColorRp = colorRpBuilder.build();

        copyDepthFb = Framebuffer.builder(width, height, 1, false)
                .setFormat(VK_FORMAT_R32_SFLOAT)
                .setLinearFiltering(false)
                .build();
        RenderPass.Builder depthRpBuilder = RenderPass.builder(copyDepthFb);
        depthRpBuilder.getColorAttachmentInfo()
                .setOps(VK_ATTACHMENT_LOAD_OP_DONT_CARE, VK_ATTACHMENT_STORE_OP_STORE)
                .setFinalLayout(VK_LAYOUT_SHADER_READ_ONLY);
        copyDepthRp = depthRpBuilder.build();

        copyWidth = width;
        copyHeight = height;
        copyColorFormat = colorFormat;
    }

    private static long getOrCreateDepthOnlyView(VulkanImage mcDepth) throws IllegalAccessException {
        long imageId = IMAGE_ID_FIELD.getLong(mcDepth);
        if (imageId != lastDepthImageId || depthOnlyView == 0L) {
            if (depthOnlyView != 0L) {
                VK10.vkDestroyImageView(Vulkan.getVkDevice(), depthOnlyView, null);
            }
            depthOnlyView = VulkanImage.createImageView(imageId, mcDepth.format, VK_IMAGE_ASPECT_DEPTH_BIT, 1, mcDepth.mipLevels);
            lastDepthImageId = imageId;
        }
        return depthOnlyView;
    }

    private static void updateDepthParams(RenderParams renderParams) {
        DEPTH_PARAMS_BUF.putFloat(0, renderParams.dhProjectionMatrix.m22);
        DEPTH_PARAMS_BUF.putFloat(4, renderParams.dhProjectionMatrix.m23);
        DEPTH_PARAMS_BUF.putFloat(8, renderParams.mcProjectionMatrix.m22);
        DEPTH_PARAMS_BUF.putFloat(12, renderParams.mcProjectionMatrix.m23);
    }

    private static void writeMatrix(DhApiMat4f mat, MappedBuffer dst) {
        Matrix4f joml = DhMat4f.createJomlMatrix(mat);
        joml.get(dst.buffer.asFloatBuffer());
    }

    private static VulkanImage extractVulkanImage(GpuTexture tex) {
        if (tex instanceof VkGpuTexture vkTex) {
            return vkTex.getVulkanImage();
        }
        return null;
    }

    private static void setupFullscreenState(boolean depthTest, boolean depthMask, int depthFunc) {
        VRenderSystem.cull = false;
        VRenderSystem.depthTest = depthTest;
        VRenderSystem.depthMask = depthMask;
        VRenderSystem.depthFun = depthFunc;
        VRenderSystem.disablePolygonOffset();
        VRenderSystem.setPolygonModeGL(GL_FILL);
        VRenderSystem.setPrimitiveTopologyGL(GL_TRIANGLES);
        VRenderSystem.colorMask(15);
        PipelineState.blendInfo.enabled = false;
    }

    private record SavedRenderState(
            boolean cull,
            boolean depthTest,
            boolean depthMask,
            int depthFun,
            int topology,
            int polygonMode,
            int colorMask,
            boolean blendEnabled,
            int srcRgb,
            int dstRgb,
            int srcAlpha,
            int dstAlpha,
            int blendOp
    ) {
        static SavedRenderState capture() {
            return new SavedRenderState(
                    VRenderSystem.cull,
                    VRenderSystem.depthTest,
                    VRenderSystem.depthMask,
                    VRenderSystem.depthFun,
                    VRenderSystem.topology,
                    VRenderSystem.polygonMode,
                    VRenderSystem.colorMask,
                    PipelineState.blendInfo.enabled,
                    PipelineState.blendInfo.srcRgbFactor,
                    PipelineState.blendInfo.dstRgbFactor,
                    PipelineState.blendInfo.srcAlphaFactor,
                    PipelineState.blendInfo.dstAlphaFactor,
                    PipelineState.blendInfo.blendOp
            );
        }

        void restore() {
            VRenderSystem.cull = cull;
            VRenderSystem.depthTest = depthTest;
            VRenderSystem.depthMask = depthMask;
            VRenderSystem.depthFun = depthFun;
            VRenderSystem.topology = topology;
            VRenderSystem.polygonMode = polygonMode;
            VRenderSystem.colorMask = colorMask;
            PipelineState.blendInfo.enabled = blendEnabled;
            PipelineState.blendInfo.srcRgbFactor = srcRgb;
            PipelineState.blendInfo.dstRgbFactor = dstRgb;
            PipelineState.blendInfo.srcAlphaFactor = srcAlpha;
            PipelineState.blendInfo.dstAlphaFactor = dstAlpha;
            PipelineState.blendInfo.blendOp = blendOp;
        }
    }
}
