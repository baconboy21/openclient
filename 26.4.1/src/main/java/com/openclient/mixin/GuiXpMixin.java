package com.openclient.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Change Hypixel Stars: the green level number above the hotbar shows your star. */
@Mixin(Hud.class)
public abstract class GuiXpMixin {
    @Redirect(method = "extractHotbarAndDecorations", at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/LocalPlayer;experienceLevel:I"), require = 0)
    private int oc$level(LocalPlayer p) {
        return com.openclient.SelfName.xpLevel(p.experienceLevel);
    }
}
