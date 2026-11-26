/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.vulkanmod.vulkan.shader.Uniforms
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package io.github.compat.vmcdh.mixin.beryl;

import io.github.compat.vmcdh.beryl.BerylIntegration;
import net.vulkanmod.vulkan.shader.Uniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={Uniforms.class}, remap=false)
public class UniformsMixin {
    @Inject(method={"setupDefaultUniforms"}, at={@At(value="TAIL")})
    private static void vmcdh$wrapFogEnd(CallbackInfo ci) {
        BerylIntegration.onDefaultUniforms();
    }
}

