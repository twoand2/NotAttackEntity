package com.twotwo.notattackentity.mixin;

import com.twotwo.notattackentity.common.GuardLogic;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 키 입력이 다른 모드에 나눠지기 직전에 끼어든다. 엔티티를 보고 보호 키를 눌렀을 때만 입력을 가져간다.
 * keyPress(long, int, int, int, int)는 1.16 ~ 1.21.8에서 같고, 1.21.9부터 바뀌었다 → 그 버전부터 이 파일을 고칠 것.
 */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void notattackentity$takeKeyOnEntity(long window, int keyCode, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (window == minecraft.getWindow().getWindow() && GuardLogic.onKeyPress(minecraft, keyCode, scanCode, action)) {
            ci.cancel();
        }
    }
}
