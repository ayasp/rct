package kr.leegym.rctsummon;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * トレーナーの卵。右クリックでその卵に埋め込まれたトレーナーとバトルを開始する。
 * 卵の中身はSummonLogic.Result の結果をプレイヤーにチャットで返す。
 */
public class TrainerEggItem extends Item {

    public TrainerEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResultHolder.success(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.pass(stack);
        }

        String trainerId = stack.get(ModComponents.TRAINER_ID.get());
        if (trainerId == null || trainerId.isEmpty()) {
            serverPlayer.sendSystemMessage(Component.literal("この卵にはトレーナーが設定されていません。"));
            return InteractionResultHolder.fail(stack);
        }

        SummonLogic.Result result = SummonLogic.fight(serverPlayer, trainerId);
        serverPlayer.sendSystemMessage(Component.literal(result.message(trainerId)));
        if (result == SummonLogic.Result.OK) {
            stack.consume(1, player);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public Component getName(ItemStack stack) {
        String trainerId = stack.get(ModComponents.TRAINER_ID.get());
        if (trainerId == null || trainerId.isEmpty()) {
            return super.getName(stack);
        }
        if (SummonLogic.NEXT_TOKEN.equals(trainerId)) {
            return Component.literal("トレーナーの卵: 次の目標");
        }
        return Component.literal("トレーナーの卵: " + trainerId);
    }
}
