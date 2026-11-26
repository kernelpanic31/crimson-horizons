/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.vulkanmod.vulkan.shader.layout.Uniform
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.ModifyVariable
 */
package io.github.compat.vmcdh.mixin;

import net.vulkanmod.vulkan.shader.layout.Uniform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value={Uniform.class}, remap=false)
public class UniformMixin {
    @ModifyVariable(method={"createUniformInfo(Ljava/lang/String;Ljava/lang/String;)Lnet/vulkanmod/vulkan/shader/layout/Uniform$Info;"}, at=@At(value="HEAD"), argsOnly=true, ordinal=0)
    private static String vmcdh$scalarAsInt(String type) {
        return type.equals("bool") || type.equals("uint") ? "int" : type;
    }
}

