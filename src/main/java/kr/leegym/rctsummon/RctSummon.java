package kr.leegym.rctsummon;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(RctSummon.MOD_ID)
public final class RctSummon {
    public static final String MOD_ID = "rctsummon";

    public RctSummon(IEventBus modBus) {
        ModComponents.COMPONENTS.register(modBus);
        ModItems.ITEMS.register(modBus);
        NeoForge.EVENT_BUS.addListener(this::onRegisterCommands);
    }

    private void onRegisterCommands(RegisterCommandsEvent event) {
        SummonCommands.register(event.getDispatcher());
    }
}
