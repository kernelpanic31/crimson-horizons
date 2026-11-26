/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  com.llamalad7.mixinextras.injector.ModifyReturnValue
 *  com.llamalad7.mixinextras.sugar.Local
 *  net.vulkanmod.render.shader.ShaderLoadUtil
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 */
package io.github.compat.vmcdh.mixin.beryl;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.compat.vmcdh.beryl.BerylWaterPatch;
import net.vulkanmod.render.shader.ShaderLoadUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value={ShaderLoadUtil.class}, remap=false)
public class ShaderLoadUtilMixin {
    @ModifyReturnValue(method={"loadShader(Ljava/lang/String;Ljava/lang/String;Ljava/util/List;)Ljava/lang/String;"}, at={@At(value="RETURN")})
    private static String vmcdh$patchBerylWater(String src, @Local(argsOnly=true, ordinal=0) String path, @Local(argsOnly=true, ordinal=1) String file) {
        return BerylWaterPatch.patch(path, file, src);
    }
}

