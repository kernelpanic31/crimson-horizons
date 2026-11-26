package io.github.compat.vmcdh.mixin.dh;

import com.seibel.distanthorizons.core.util.RenderUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = RenderUtil.class, remap = false)
public class RenderUtilMixin {
    @ModifyArg(
        method = "setDhProjectionMatrix",
        at = @At(
            value = "INVOKE",
            target = "Lcom/seibel/distanthorizons/core/util/RenderUtil;setClipPlanes(Lcom/seibel/distanthorizons/api/objects/math/DhApiMat4f;FFZ)V",
            ordinal = 0
        ),
        index = 3
    )
    private static boolean vmcdh$useZeroToOneClipPlanes(boolean zZeroToOne) {
        return true;
    }
}
