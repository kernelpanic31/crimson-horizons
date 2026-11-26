/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.seibel.distanthorizons.core.api.internal.ClientApi
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package io.github.compat.vmcdh.mixin.beryl;

import com.seibel.distanthorizons.core.api.internal.ClientApi;
import io.github.compat.vmcdh.beryl.BerylIntegration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={ClientApi.class}, remap=false)
public class ClientApiMixin {
    @Inject(method={"renderFadeOpaque", "renderFadeTransparent"}, at={@At(value="HEAD")}, cancellable=true)
    private void vmcdh$skipFadeUnderBeryl(CallbackInfo ci) {
        if (BerylIntegration.active()) {
            ci.cancel();
        }
    }
}

