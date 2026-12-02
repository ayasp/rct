package kr.leegym.rctsummon;

import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.world.item.Item;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(RctSummon.MOD_ID);

    public static final DeferredHolder<Item, TrainerEggItem> TRAINER_EGG =
            ITEMS.register("trainer_egg", () -> new TrainerEggItem(new Item.Properties().stacksTo(16)));

    private ModItems() {}
}
