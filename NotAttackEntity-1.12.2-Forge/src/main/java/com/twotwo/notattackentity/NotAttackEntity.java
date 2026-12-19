package com.twotwo.notattackentity;

import com.twotwo.notattackentity.core.Keys;
import com.twotwo.notattackentity.core.ProtectList;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

// ===== 버전별 코드 (1.12.2 Forge) =====
// clientSideOnly: 서버에선 로드되지 않음. acceptableRemoteVersions="*": 서버에 없어도 접속 가능
@Mod(modid = Keys.MOD_ID, name = Tags.MOD_NAME, version = Tags.MOD_VERSION,
        clientSideOnly = true, acceptedMinecraftVersions = "[1.12.2]", acceptableRemoteVersions = "*")
public class NotAttackEntity {
    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ProtectList.load(event.getModConfigurationDirectory().toPath());
        ClientRegistry.registerKeyBinding(GuardLogic112.TOGGLE_KEY);
        MinecraftForge.EVENT_BUS.register(new GuardLogic112());
    }
}
