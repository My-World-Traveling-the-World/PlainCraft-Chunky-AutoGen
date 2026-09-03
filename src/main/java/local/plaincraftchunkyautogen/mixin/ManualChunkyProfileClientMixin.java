/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.ModifyArg
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.ManualChunkyAuthority;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(targets={"local.plaincraftchunkyautogen.PlainCraftChunkyManualScreen"}, remap=false)
public abstract class ManualChunkyProfileClientMixin {
    private static final String START_PREFIX = "plaincraftchunky start ";

    @ModifyArg(method={"applySelectedAction"}, at=@At(value="INVOKE", target="Llocal/plaincraftchunkyautogen/PlainCraftChunkyAutoGenClient;sendCommand(Ljava/lang/String;)V"), index=0, require=1)
    private String plaincraft$submitServerProfile(String string) {
        if (!string.startsWith(START_PREFIX)) {
            return string;
        }
        int n = string.lastIndexOf(32);
        if (n < START_PREFIX.length()) {
            return string;
        }
        try {
            int n2 = Integer.parseInt(string.substring(n + 1));
            int n3 = ManualChunkyAuthority.encodeLegacyWorkingCount(n2);
            return string.substring(0, n + 1) + n3;
        }
        catch (NumberFormatException numberFormatException) {
            return string;
        }
    }

    @ModifyArg(method={"applySelectedAction"}, at=@At(value="INVOKE", target="Llocal/plaincraftchunkyautogen/PlainCraftChunkyProgress;markTaskSubmitted(II)V"), index=1, require=1)
    private int plaincraft$markServerResolvedConcurrency(int n) {
        return 0;
    }
}

