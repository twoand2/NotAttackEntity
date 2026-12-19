package com.twotwo.notattackentity;

import com.twotwo.notattackentity.core.Keys;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

// Forge 1.20.1은 @Mod에 클라이언트 전용 지정이 없어서, 서버에선 아무것도 하지 않게 나눔
@Mod(Keys.MOD_ID)
public class NotAttackEntity {
    public NotAttackEntity() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NotAttackEntityClient.init(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }
}
