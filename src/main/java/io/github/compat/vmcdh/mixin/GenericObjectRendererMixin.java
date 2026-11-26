/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.llamalad7.mixinextras.injector.ModifyExpressionValue
 *  com.llamalad7.mixinextras.sugar.Local
 *  com.seibel.distanthorizons.common.render.blaze.BlazeDhGenericObjectRenderer
 *  com.seibel.distanthorizons.common.render.blaze.wrappers.uniform.BlazeUniformBufferWrapper
 *  com.seibel.distanthorizons.core.render.renderer.RenderableBoxGroup
 *  org.spongepowered.asm.mixin.Final
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Shadow
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package io.github.compat.vmcdh.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.seibel.distanthorizons.common.render.blaze.BlazeDhGenericObjectRenderer;
import com.seibel.distanthorizons.common.render.blaze.wrappers.uniform.BlazeUniformBufferWrapper;
import com.seibel.distanthorizons.core.render.renderer.RenderableBoxGroup;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={BlazeDhGenericObjectRenderer.class}, remap=false)
public class GenericObjectRendererMixin {
    @Shadow
    @Final
    private ConcurrentHashMap<Long, RenderableBoxGroup> boxGroupById;
    @Unique
    private final Map<Long, BlazeUniformBufferWrapper> vmcdh$uniformsByGroupId = new HashMap<Long, BlazeUniformBufferWrapper>();

    @Inject(method={"render"}, at={@At(value="HEAD")})
    private void vmcdh$dropRemovedGroups(CallbackInfo ci) {
        this.vmcdh$uniformsByGroupId.entrySet().removeIf(e -> {
            if (this.boxGroupById.containsKey(e.getKey())) {
                return false;
            }
            ((BlazeUniformBufferWrapper)e.getValue()).close();
            return true;
        });
    }

    @ModifyExpressionValue(method={"render"}, at={@At(value="FIELD", target="Lcom/seibel/distanthorizons/common/render/blaze/BlazeDhGenericObjectRenderer;vertUniformBufferWrapper:Lcom/seibel/distanthorizons/common/render/blaze/wrappers/uniform/BlazeUniformBufferWrapper;")})
    private BlazeUniformBufferWrapper vmcdh$groupUniformsForUpload(BlazeUniformBufferWrapper shared, @Local RenderableBoxGroup boxGroup) {
        return this.vmcdh$uniformsFor(boxGroup);
    }

    @ModifyExpressionValue(method={"renderBoxGroupInstanced"}, at={@At(value="FIELD", target="Lcom/seibel/distanthorizons/common/render/blaze/BlazeDhGenericObjectRenderer;vertUniformBufferWrapper:Lcom/seibel/distanthorizons/common/render/blaze/wrappers/uniform/BlazeUniformBufferWrapper;")})
    private BlazeUniformBufferWrapper vmcdh$groupUniformsForDraw(BlazeUniformBufferWrapper shared, @Local(argsOnly=true) RenderableBoxGroup boxGroup) {
        return this.vmcdh$uniformsFor(boxGroup);
    }

    @Unique
    private BlazeUniformBufferWrapper vmcdh$uniformsFor(RenderableBoxGroup boxGroup) {
        return this.vmcdh$uniformsByGroupId.computeIfAbsent(boxGroup.getId(), id -> new BlazeUniformBufferWrapper("vertUniformBlock"));
    }
}

