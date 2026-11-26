package io.github.compat.vmcdh.mixin.dh;

import com.seibel.distanthorizons.api.enums.config.EDhApiDepthRange;
import com.seibel.distanthorizons.common.render.blaze.BlazeDhRenderApiDefinition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlazeDhRenderApiDefinition.class, remap = false)
public class BlazeDhRenderApiDefinitionMixin {
    @Inject(method = "getDepthRange", at = @At("HEAD"), cancellable = true)
    private void vmcdh$useZeroToOneDepthRange(CallbackInfoReturnable<EDhApiDepthRange> cir) {
        cir.setReturnValue(EDhApiDepthRange.ZERO_TO_POS_ONE);
    }
}
