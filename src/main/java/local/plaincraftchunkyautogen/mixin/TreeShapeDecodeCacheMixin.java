/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.spongepowered.asm.mixin.Mixin
 *  org.spongepowered.asm.mixin.Pseudo
 *  org.spongepowered.asm.mixin.injection.At
 *  org.spongepowered.asm.mixin.injection.Redirect
 */
package local.plaincraftchunkyautogen.mixin;

import local.plaincraftchunkyautogen.TreeShapeDecodeCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets={"tannyjung.tanshugetrees_handcode.systems.Caches$TreeShape"}, remap=false)
public abstract class TreeShapeDecodeCacheMixin {
    @Redirect(method={"getTreeShapeSize", "getTreeShapeBlockCount", "getTreeShapeData"}, at=@At(value="INVOKE", target="Ltannyjung/tanshugetrees_handcode/systems/Caches$TreeShape;getTreeShape(Ljava/lang/String;)V"), remap=false, require=0)
    private static void plaincraft$decodeOnce(String string) {
        TreeShapeDecodeCache.ensureDecoded(string);
    }
}

