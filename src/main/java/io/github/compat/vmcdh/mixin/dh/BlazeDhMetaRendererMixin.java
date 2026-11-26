package io.github.compat.vmcdh.mixin.dh;

import com.seibel.distanthorizons.common.render.blaze.BlazeDhMetaRenderer;
import com.seibel.distanthorizons.core.render.RenderParams;
import io.github.compat.vmcdh.render.VulkanDhCompositor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlazeDhMetaRenderer.class, remap = false)
public class BlazeDhMetaRendererMixin {
    @Inject(method = "copyToMcTexture", at = @At("HEAD"), cancellable = true)
    private void vmcdh$compositeToMcTarget(RenderParams renderParams, CallbackInfo ci) {
        if (VulkanDhCompositor.compositePhase1(renderParams)) {
            ci.cancel();
        }
    }
}
