/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.fabricmc.api.ClientModInitializer
 */
package io.github.compat.vmcdh;

import io.github.compat.vmcdh.beryl.BerylIntegration;
import net.fabricmc.api.ClientModInitializer;

public class VmcDhCompat
implements ClientModInitializer {
    public void onInitializeClient() {
        if (BerylIntegration.BERYL_LOADED) {
            BerylIntegration.init();
        }
    }
}

