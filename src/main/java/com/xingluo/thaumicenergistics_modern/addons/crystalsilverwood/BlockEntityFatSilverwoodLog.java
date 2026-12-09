package com.xingluo.thaumicenergistics_modern.addons.crystalsilverwood;

import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 富脂银树原木的生长状态：只存"离下一次升阶还差几次随机刻"。
 *
 * <p>阶段本身放在方块状态里，客户端因此不需要同步任何东西；方块实体只为进度和停滞逻辑存在。
 *
 * <p>口径：每 {@link #RANDOM_TICKS_PER_STAGE} 次随机刻尝试升一阶，每次升阶向所在区块抽
 * {@link #VIS_PER_STAGE} 点 Vis。抽不到就停在满进度原地等，不倒退、不扣半点——这样"灵气断供"
 * 表现为暂停而不是白跑。阶段 4 不落盘：一走到 4 就按 3 个碎片溢出并立刻回阶段 0，
 * 等于拖延惩罚，也是唯一能被自动化收走的口子。
 */
public class BlockEntityFatSilverwoodLog extends BlockEntity {

    /** 每阶需要的随机刻次数。AE 母岩的四阶段只给形态不给时长，节拍完全由这个常量决定。 */
    public static final int RANDOM_TICKS_PER_STAGE = 8;

    /** 每升一阶从区块抽走的 Vis。 */
    public static final float VIS_PER_STAGE = 5.0F;

    private static final int RIPE_OVERFLOW_STAGE = 4;
    private static final int OVERFLOW_SHARDS = 3;
    private static final String GROWTH_TAG = "growth";

    private int growth;

    public BlockEntityFatSilverwoodLog(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** 推进一次生长节拍：攒满次数后先要 Vis，再结算升阶或溢出。 */
    public void grow(ServerLevel level, BlockPos pos, BlockState state) {
        growth++;
        if (growth < RANDOM_TICKS_PER_STAGE) {
            setChanged();
            return;
        }
        if (AuraHelper.getVis(level, pos) < VIS_PER_STAGE) {
            setChanged();
            return;
        }
        AuraHelper.drainVis(level, pos, VIS_PER_STAGE, false);
        growth = 0;
        int next = state.getValue(BlockFatSilverwoodLog.STAGE) + 1;
        if (next >= RIPE_OVERFLOW_STAGE) {
            BlockFatSilverwoodLog.popShards(level, pos, OVERFLOW_SHARDS);
            next = 0;
        }
        level.setBlock(pos, state.setValue(BlockFatSilverwoodLog.STAGE, next), Block.UPDATE_ALL);
        setChanged();
    }

    /** 玩家收割后把进度一起清零，避免"刚摘完就立刻再熟"。 */
    public void resetGrowth() {
        growth = 0;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(GROWTH_TAG, growth);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        growth = tag.getInt(GROWTH_TAG);
    }
}
