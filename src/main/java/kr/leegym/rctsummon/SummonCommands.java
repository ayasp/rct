package kr.leegym.rctsummon;

import com.gitlab.srcmc.rctmod.api.RCTMod;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * /rctsummon fight <trainer>   その場で指定トレーナーとバトル
 * /rctsummon egg <trainer>     指定トレーナーの卵を入手
 * どちらもOP権限（レベル2）が必要。
 */
public final class SummonCommands {

    private SummonCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("rctsummon")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("fight")
                                .then(Commands.argument("trainer", StringArgumentType.string())
                                        .suggests((ctx, builder) -> suggestTrainers(builder))
                                        .executes(SummonCommands::runFight)))
                        .then(Commands.literal("egg")
                                .then(Commands.argument("trainer", StringArgumentType.string())
                                        .suggests((ctx, builder) -> suggestTrainers(builder))
                                        .executes(SummonCommands::runEgg)))
        );
    }

    private static int runFight(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception e) {
            src.sendFailure(Component.literal("プレイヤーのみ実行できます。"));
            return 0;
        }
        String trainerId = StringArgumentType.getString(ctx, "trainer");
        SummonLogic.Result result = SummonLogic.fight(player, trainerId);
        if (result == SummonLogic.Result.OK) {
            src.sendSuccess(() -> Component.literal(result.message(trainerId)), false);
            return 1;
        }
        src.sendFailure(Component.literal(result.message(trainerId)));
        return 0;
    }

    private static int runEgg(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception e) {
            src.sendFailure(Component.literal("プレイヤーのみ実行できます。"));
            return 0;
        }
        String trainerId = StringArgumentType.getString(ctx, "trainer");
        if (!RCTMod.getInstance().getTrainerManager().isValidId(trainerId)) {
            src.sendFailure(Component.literal("トレーナーID「" + trainerId + "」は存在しません。"));
            return 0;
        }

        ItemStack egg = new ItemStack(ModItems.TRAINER_EGG.get());
        egg.set(ModComponents.TRAINER_ID.get(), trainerId);
        if (!player.getInventory().add(egg)) {
            player.drop(egg, false);
        }
        src.sendSuccess(() -> Component.literal("トレーナーの卵（" + trainerId + "）を付与しました。"), false);
        return 1;
    }

    private static java.util.concurrent.CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> suggestTrainers(
            com.mojang.brigadier.suggestion.SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(
                RCTMod.getInstance().getTrainerManager().getAllData()
                        .map(java.util.Map.Entry::getKey),
                builder);
    }
}
