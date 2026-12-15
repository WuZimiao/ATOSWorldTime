package tw.toukou.atosworldtime.forge;

import dev.architectury.platform.forge.EventBuses;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import tw.toukou.atosworldtime.mc.ATOSWorldTimeCommon;

@Mod(ATOSWorldTimeCommon.MOD_ID)
public final class ATOSWorldTimeForge {
    public ATOSWorldTimeForge() {
        EventBuses.registerModEventBus(ATOSWorldTimeCommon.MOD_ID, FMLJavaModLoadingContext.get().getModEventBus());
        ATOSWorldTimeCommon.init();
    }
}
