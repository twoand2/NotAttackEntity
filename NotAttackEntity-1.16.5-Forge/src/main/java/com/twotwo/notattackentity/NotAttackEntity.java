package com.twotwo.notattackentity;

import com.twotwo.notattackentity.core.Keys;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;

// Forge 1.16.5는 @Mod에 클라이언트 전용 지정이 없어서, 서버에선 아무것도 하지 않게 나눔
@Mod(Keys.MOD_ID)
public class NotAttackEntity {
    public NotAttackEntity() {
        // 서버에 없어도 접속 가능 (1.16.5는 mods.toml의 displayTest 대신 코드로 지정)
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.DISPLAYTEST,
                () -> Pair.of(() -> FMLNetworkConstants.IGNORESERVERONLY, (remote, isServer) -> true));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NotAttackEntityClient.init(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }
}
