package kr.leegym.rctsummon;

import com.gitlab.srcmc.rctmod.api.RCTMod;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * /rctsummon next              現在のシリーズの次の目標とバトル（全員可）
 * /rctsummon fight <trainer>   指定トレーナーとバトル（OP）。trainer に @next も可
 * /rctsummon egg <trainer>     指定トレーナーの卵を入手（OP）。trainer に @next も可
 */
public final class SummonCommands {

    private SummonCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("rctsummon")
                        .then(Commands.literal("next")
                                .executes(ctx -> runFight(ctx, SummonLogic.NEXT_TOKEN)))
                        .then(Commands.literal("fight")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("trainer", StringArgumentType.string())
                                        .suggests((ctx, builder) -> suggestTrainers(builder))
                                        .executes(ctx -> runFight(ctx, StringArgumentType.getString(ctx, "trainer")))))
                        .then(Commands.literal("egg")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.argument("trainer", StringArgumentType.string())
                                        .suggests((ctx, builder) -> suggestTrainers(builder))
                                        .executes(SummonCommands::runEgg)))
        );
    }

    private static int runFight(CommandContext<CommandSourceStack> ctx, String trainerArg) {
        CommandSourceStack src = ctx.getSource();
        ServerPlayer player;
        try {
            player = src.getPlayerOrException();
        } catch (Exception e) {
            src.sendFailure(Component.literal("プレイヤーのみ実行できます。"));
            return 0;
        }
        SummonLogic.Result result = SummonLogic.fight(player, trainerArg);
        String message = result.message(trainerArg);
        if (result == SummonLogic.Result.OK) {
            src.sendSuccess(() -> Component.literal(message), false);
            return 1;
        }
        src.sendFailure(Component.literal(message));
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
        if (!SummonLogic.NEXT_TOKEN.equals(trainerId)
                && !RCTMod.getInstance().getTrainerManager().isValidId(trainerId)) {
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

    private static CompletableFuture<Suggestions> suggestTrainers(SuggestionsBuilder builder) {
        var ids = RCTMod.getInstance().getTrainerManager().getAllData().map(Map.Entry::getKey);
        return SharedSuggestionProvider.suggest(
                java.util.stream.Stream.concat(java.util.stream.Stream.of(SummonLogic.NEXT_TOKEN), ids),
                builder);
    }
}
