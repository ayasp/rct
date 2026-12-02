package kr.leegym.rctsummon;

import com.gitlab.srcmc.rctmod.api.RCTMod;
import com.gitlab.srcmc.rctmod.api.data.save.TrainerPlayerData;
import com.gitlab.srcmc.rctmod.api.service.SeriesManager;
import com.gitlab.srcmc.rctmod.api.service.TrainerManager;
import com.gitlab.srcmc.rctmod.world.entities.TrainerMob;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;

/** コマンドと卵から共通で使うバトル開始処理。 */
public final class SummonLogic {

    /** 卵のトレーナーIDにこの値を入れると「現在の次の目標」を指す。 */
    public static final String NEXT_TOKEN = "@next";

    /** 前方へ探すときの基準距離（ブロック） */
    private static final int SPAWN_DISTANCE = 3;
    /** 空きが見つからないときに周囲を探す最大半径 */
    private static final int SEARCH_RADIUS = 8;

    public enum Result {
        OK,
        UNKNOWN_ID,
        NO_NEXT_TARGET,
        IN_BATTLE,
        SPAWN_FAILED,
        BATTLE_FAILED;

        public String message(String trainerId) {
            return switch (this) {
                case OK -> "トレーナー「" + trainerId + "」とのバトルを開始しました。";
                case UNKNOWN_ID -> "トレーナーID「" + trainerId + "」は存在しません。";
                case NO_NEXT_TARGET -> "現在のシリーズで挑戦できる次の目標がありません。";
                case IN_BATTLE -> "既にバトル中のため開始できません。";
                case SPAWN_FAILED -> "トレーナーをスポーンできませんでした（周囲に立てるスペースが見つかりません）。";
                case BATTLE_FAILED -> "バトルを開始できませんでした。";
            };
        }
    }

    private SummonLogic() {}

    /** 「@next」なら次の目標のIDを返す。見つからなければ empty。 */
    public static Optional<String> nextTargetId(ServerPlayer player) {
        RCTMod rct = RCTMod.getInstance();
        TrainerPlayerData data = rct.getTrainerManager().getData(player);
        if (data == null) {
            return Optional.empty();
        }
        SeriesManager.SeriesGraph graph = rct.getSeriesManager().getGraph(data.getCurrentSeries());
        if (graph == null) {
            return Optional.empty();
        }
        SeriesManager.SeriesGraph next = graph.getNext(data.getDefeatedTrainerIds());
        List<String> ids = next.stream().map(SeriesManager.TrainerNode::id).toList();
        return ids.stream().findFirst();
    }

    public static Result fight(ServerPlayer player, String requestedId) {
        RCTMod rct = RCTMod.getInstance();
        TrainerManager trainers = rct.getTrainerManager();

        String trainerId = requestedId;
        if (NEXT_TOKEN.equals(requestedId)) {
            Optional<String> next = nextTargetId(player);
            if (next.isEmpty()) {
                return Result.NO_NEXT_TARGET;
            }
            trainerId = next.get();
        }

        if (!trainers.isValidId(trainerId)) {
            return Result.UNKNOWN_ID;
        }
        if (rct.isInBattle(player)) {
            return Result.IN_BATTLE;
        }

        BlockPos pos = findSpawnPos(player);
        if (pos == null) {
            return Result.SPAWN_FAILED;
        }
        TrainerMob mob = forceSpawn(rct, player, trainerId, pos);
        if (mob == null) {
            return Result.SPAWN_FAILED;
        }
        return rct.makeBattle(mob, player) ? Result.OK : Result.BATTLE_FAILED;
    }

    private static Method spawnForMethod;

    /**
     * RCT の attemptSpawnFor は確率判定や同名トレーナーの重複判定で大半が弾かれるため、
     * 判定を省いて内部の spawnFor を直接呼ぶ（座標の安全確認は findSpawnPos で済ませている）。
     */
    private static TrainerMob forceSpawn(RCTMod rct, ServerPlayer player, String trainerId, BlockPos pos) {
        try {
            if (spawnForMethod == null) {
                Method m = rct.getTrainerSpawner().getClass().getDeclaredMethod(
                        "spawnFor", net.minecraft.world.entity.player.Player.class, String.class,
                        BlockPos.class, boolean.class, boolean.class);
                m.setAccessible(true);
                spawnForMethod = m;
            }
            return (TrainerMob) spawnForMethod.invoke(rct.getTrainerSpawner(), player, trainerId, pos, false, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("RCT の spawnFor を呼び出せませんでした", e);
        }
    }

    /**
     * 前方を優先し、無理なら周囲を距離順に探索して、
     * 「足元が固体・自分と頭上が空気」の位置を返す（RCTの canSpawnAt と同じ条件）。
     */
    static BlockPos findSpawnPos(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos origin = player.blockPosition();
        BlockPos front = frontOf(player);

        if (isSpawnable(level, front)) {
            return front;
        }
        for (int r = 1; r <= SEARCH_RADIUS; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    // 外周のみを見る（内側は既に調べた）
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    BlockPos candidate = origin.offset(dx, 0, dz);
                    if (isSpawnable(level, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        // 同じ高さで見つからなければ上下に少しずらして探す
        for (int dy = -2; dy <= 2; dy++) {
            BlockPos candidate = origin.offset(0, dy, 0);
            if (isSpawnable(level, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isSpawnable(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return false;
        return !level.getBlockState(pos.below()).isAir()
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.above()).isAir();
    }

    /** プレイヤーの向きに SPAWN_DISTANCE ブロック先の位置（水平方向のみ）。 */
    private static BlockPos frontOf(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        double dx = look.x;
        double dz = look.z;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1e-6) {
            return player.blockPosition();
        }
        int ox = (int) Math.round(dx / len * SPAWN_DISTANCE);
        int oz = (int) Math.round(dz / len * SPAWN_DISTANCE);
        return player.blockPosition().offset(ox, 0, oz);
    }
}
