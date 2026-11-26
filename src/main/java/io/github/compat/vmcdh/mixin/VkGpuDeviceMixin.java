/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.llamalad7.mixinextras.injector.ModifyExpressionValue
 *  com.llamalad7.mixinextras.sugar.Local
 *  com.mojang.blaze3d.pipeline.RenderPipeline
 *  net.vulkanmod.render.engine.VkGpuDevice
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 */
package io.github.compat.vmcdh.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import io.github.compat.vmcdh.beryl.BerylIntegration;
import io.github.compat.vmcdh.beryl.BerylShaderPatch;
import io.github.compat.vmcdh.shader.DhShaderFixer;
import net.vulkanmod.render.engine.VkGpuDevice;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value={VkGpuDevice.class}, remap=false)
public class VkGpuDeviceMixin {
    @ModifyExpressionValue(method={"compilePipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/blaze3d/shaders/ShaderSource;)V"}, at={@At(value="INVOKE", target="Lcom/mojang/blaze3d/preprocessor/GlslPreprocessor;injectDefines(Ljava/lang/String;Lnet/minecraft/client/renderer/ShaderDefines;)Ljava/lang/String;")}, require=2)
    private String vmcdh$fixDhShader(String src, @Local(argsOnly=true) RenderPipeline pipeline) {
        if (!pipeline.getLocation().getNamespace().equals("distanthorizons")) {
            return src;
        }
        String fixed = DhShaderFixer.fix(src);
        if (!BerylIntegration.BERYL_LOADED) {
            return fixed;
        }
        return pipeline.getLocation().getPath().equals("generic_objects") ? BerylShaderPatch.patchGeneric(fixed) : BerylShaderPatch.patch(fixed);
    }
}

