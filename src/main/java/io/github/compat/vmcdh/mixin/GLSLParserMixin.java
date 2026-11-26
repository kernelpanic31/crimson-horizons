/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.llamalad7.mixinextras.injector.ModifyExpressionValue
 *  net.vulkanmod.vulkan.shader.converter.GLSLParser
 *  net.vulkanmod.vulkan.shader.layout.Uniform$Info
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 */
package io.github.compat.vmcdh.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.vulkanmod.vulkan.shader.converter.GLSLParser;
import net.vulkanmod.vulkan.shader.layout.Uniform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value={GLSLParser.class}, remap=false)
public class GLSLParserMixin {
    @ModifyExpressionValue(method={"createUBOs"}, at={@At(value="INVOKE", target="Lnet/vulkanmod/vulkan/shader/layout/Uniform;createUniformInfo(Ljava/lang/String;Ljava/lang/String;)Lnet/vulkanmod/vulkan/shader/layout/Uniform$Info;", ordinal=0)})
    private Uniform.Info vmcdh$resolveSupplier(Uniform.Info info) {
        info.setupSupplier();
        return info;
    }
}

