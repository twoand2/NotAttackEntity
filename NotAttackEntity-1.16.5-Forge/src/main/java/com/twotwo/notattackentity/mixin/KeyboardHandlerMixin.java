package com.twotwo.notattackentity.mixin;

import com.twotwo.notattackentity.GuardLogic116;
import net.minecraft.client.KeyboardListener;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** common-mc의 KeyboardHandlerMixin과 같음(1.16.5에선 클래스 이름이 KeyboardListener). 1.16.5 로직(GuardLogic116)을 부른다. */
@Mixin(KeyboardListener.class)
public abstract class KeyboardHandlerMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void notattackentity$takeKeyOnEntity(long window, int keyCode, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (window == minecraft.getWindow().getWindow() && GuardLogic116.onKeyPress(minecraft, keyCode, scanCode, action)) {
            ci.cancel();
        }
    }
}
