/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.seibel.distanthorizons.common.wrappers.world.ClientLevelWrapper
 *  com.seibel.distanthorizons.core.api.internal.ClientApi
 *  com.seibel.distanthorizons.core.api.internal.rendering.DhRenderState
 *  com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.multiplayer.ClientLevel
 *  net.vulkanmod.render.chunk.WorldRenderer
 *  net.vulkanmod.render.vertex.TerrainRenderType
 *  org.joml.Matrix4f
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Unique
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Inject
 *  org.spongepowered.asm.mixin.injection.callback.CallbackInfo
 */
package io.github.compat.vmcdh.mixin;

import com.seibel.distanthorizons.common.wrappers.world.ClientLevelWrapper;
import com.seibel.distanthorizons.core.api.internal.ClientApi;
import com.seibel.distanthorizons.core.api.internal.rendering.DhRenderState;
import com.seibel.distanthorizons.core.wrapperInterfaces.world.IClientLevelWrapper;
import io.github.compat.vmcdh.beryl.BerylIntegration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.vulkanmod.render.chunk.WorldRenderer;
import net.vulkanmod.render.vertex.TerrainRenderType;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={WorldRenderer.class}, remap=false)
public class WorldRendererMixin {
    @Unique
    private static final Logger VMCDH$LOGGER = LoggerFactory.getLogger((String)"vmc_dh_compat");
    @Unique
    private static String vmcdh$lastSkipReason = "";

    @Inject(method={"renderSectionLayer"}, at={@At(value="HEAD")})
    private void vmcdh$renderLods(TerrainRenderType renderType, double camX, double camY, double camZ, Matrix4f modelView, Matrix4f projection, CallbackInfo ci) {
        if (renderType != TerrainRenderType.SOLID && renderType != TerrainRenderType.TRANSLUCENT) {
            return;
        }
        if (renderType == TerrainRenderType.SOLID) {
            BerylIntegration.beforeDhRender();
        }
        DhRenderState state = ClientApi.RENDER_STATE;
        state.clientLevelWrapper = ClientLevelWrapper.getWrapperIfDifferent((IClientLevelWrapper)state.clientLevelWrapper, (ClientLevel)Minecraft.getInstance().level);
        String reason = state.unableToRenderBecause();
        if (!reason.isEmpty()) {
            if (!reason.equals(vmcdh$lastSkipReason)) {
                VMCDH$LOGGER.warn("Skipping DH render: {}", (Object)reason);
                vmcdh$lastSkipReason = reason;
            }
            return;
        }
        if (renderType == TerrainRenderType.SOLID) {
            BerylIntegration.runDhRender(() -> ClientApi.INSTANCE.renderLods());
            BerylIntegration.markLodsRendered();
        } else {
            BerylIntegration.runDhRender(() -> ClientApi.INSTANCE.renderDeferredLodsForShaders());
        }
    }
}

