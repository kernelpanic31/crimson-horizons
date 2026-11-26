/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.beryl.render.RenderingPipeline
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package io.github.compat.vmcdh.mixin.beryl;

import io.github.compat.vmcdh.beryl.BerylLodCompositor;
import net.beryl.render.RenderingPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={RenderingPipeline.class}, remap=false)
public class RenderingPipelineMixin {
    @Inject(method={"copyAndBindFramebuffer"}, at={@At(value="HEAD")})
    private static void vmcdh$compositeLods(CallbackInfo ci) {
        BerylLodCompositor.composite();
    }
}

