package com.twotwo.notattackentity.mixin;

import com.twotwo.notattackentity.common.GuardLogic;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 키 입력이 다른 모드에 나눠지기 직전에 끼어든다. 엔티티를 보고 보호 키를 눌렀을 때만 입력을 가져간다.
 * 26.x: keyPress(long handle, int action, KeyEvent event) (1.21.9부터 이 모양).
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void notattackentity$takeKeyOnEntity(long handle, int action, KeyEvent event, CallbackInfo ci) {
        if (handle == minecraft.getWindow().handle() && GuardLogic.onKeyPress(minecraft, event, action)) {
            ci.cancel();
        }
    }
}
