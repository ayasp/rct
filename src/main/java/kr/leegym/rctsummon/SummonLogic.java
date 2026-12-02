package kr.leegym.rctsummon;

import com.gitlab.srcmc.rctmod.api.RCTMod;
import com.gitlab.srcmc.rctmod.api.service.TrainerManager;
import com.gitlab.srcmc.rctmod.world.entities.TrainerMob;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** コマンドと卵から共通で使うバトル開始処理。 */
public final class SummonLogic {

    /** プレイヤーの前方にスポーンさせる距離（ブロック） */
    private static final int SPAWN_DISTANCE = 3;

    public enum Result {
        OK,
        UNKNOWN_ID,
        IN_BATTLE,
        SPAWN_FAILED,
        BATTLE_FAILED;

        public String message(String trainerId) {
            return switch (this) {
                case OK -> "トレーナー「" + trainerId + "」とのバトルを開始しました。";
                case UNKNOWN_ID -> "トレーナーID「" + trainerId + "」は存在しません。";
                case IN_BATTLE -> "既にバトル中のため開始できません。";
                case SPAWN_FAILED -> "トレーナーをスポーンできませんでした（周囲が狭い可能性があります）。";
                case BATTLE_FAILED -> "バトルを開始できませんでした。";
            };
        }
    }

    private SummonLogic() {}

    public static Result fight(ServerPlayer player, String trainerId) {
        RCTMod rct = RCTMod.getInstance();
        TrainerManager trainers = rct.getTrainerManager();

        if (!trainers.isValidId(trainerId)) {
            return Result.UNKNOWN_ID;
        }
        if (rct.isInBattle(player)) {
            return Result.IN_BATTLE;
        }

        BlockPos pos = frontOf(player);
        TrainerMob mob = rct.getTrainerSpawner().attemptSpawnFor(player, trainerId, pos);
        if (mob == null) {
            return Result.SPAWN_FAILED;
        }
        return rct.makeBattle(mob, player) ? Result.OK : Result.BATTLE_FAILED;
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
