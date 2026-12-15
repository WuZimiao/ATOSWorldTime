package tw.toukou.atosworldtime.fabric;

import net.fabricmc.api.ModInitializer;
import tw.toukou.atosworldtime.mc.ATOSWorldTimeCommon;

public final class ATOSWorldTimeFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        ATOSWorldTimeCommon.init();
    }
}
