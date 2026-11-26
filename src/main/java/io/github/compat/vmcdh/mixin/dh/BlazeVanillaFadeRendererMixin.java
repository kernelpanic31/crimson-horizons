package io.github.compat.vmcdh.mixin.dh;

import com.seibel.distanthorizons.common.render.blaze.postProcessing.BlazeVanillaFadeRenderer;
import com.seibel.distanthorizons.core.render.RenderParams;
import io.github.compat.vmcdh.render.VulkanDhCompositor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlazeVanillaFadeRenderer.class, remap = false)
public class BlazeVanillaFadeRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vmcdh$renderVanillaFade(RenderParams renderParams, CallbackInfo ci) {
        if (VulkanDhCompositor.renderVanillaFade(renderParams)) {
            ci.cancel();
        }
    }
}
