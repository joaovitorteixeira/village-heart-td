package dev.jvthecoder.tdcore.barracks;

import dev.jvthecoder.tdcore.registry.TdRegistries;
import dev.jvthecoder.tdcore.unit.UnitEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The Barracks Board: the controller of a Barracks. Every bed within {@link #BED_RADIUS} houses one unit,
 * so beds cap the army. Recruits train here (use a class's training item on a Recruit nearby), and the
 * trained unit lives here. Right-click shows beds, residents and who is training.
 */
public class BarracksBlock extends Block {
    public static final int BED_RADIUS = 8;
    /** How far from a Recruit to look for a Barracks Board when training starts. */
    public static final int SEARCH_RADIUS = 16;
    /** Units counted as residents are searched this far around the board. */
    private static final int RESIDENT_RADIUS = 96;

    public BarracksBlock(Properties properties) {
        super(properties);
    }

    /** Beds near the board, and the units that live or train there. */
    public record Housing(int beds, int residents, List<UnitEntity> training) {
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel serverLevel) {
            Housing housing = housing(serverLevel, pos);
            player.displayClientMessage(Component.translatable("message.tdcore.barracks_status", housing.residents(), housing.beds())
                    .withStyle(ChatFormatting.GOLD), false);
            for (UnitEntity unit : housing.training()) {
                if (unit.getTraining() != null) {
                    player.displayClientMessage(Component.literal(" - ").append(unit.getTraining().status()).withStyle(ChatFormatting.YELLOW), false);
                }
            }
            if (housing.beds() == 0) {
                player.displayClientMessage(Component.translatable("message.tdcore.barracks_no_beds", BED_RADIUS).withStyle(ChatFormatting.GRAY), false);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public static Housing housing(ServerLevel level, BlockPos board) {
        int beds = 0;
        for (BlockPos pos : BlockPos.betweenClosed(board.offset(-BED_RADIUS, -BED_RADIUS / 2, -BED_RADIUS),
                board.offset(BED_RADIUS, BED_RADIUS / 2, BED_RADIUS))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.HEAD) {
                beds++;
            }
        }
        List<UnitEntity> units = level.getEntitiesOfClass(UnitEntity.class, new AABB(board).inflate(RESIDENT_RADIUS),
                u -> board.equals(u.getHome()) || (u.getTraining() != null && board.equals(u.getTraining().barracks())));
        List<UnitEntity> training = units.stream().filter(UnitEntity::isTraining).toList();
        return new Housing(beds, units.size(), training);
    }

    /** The closest Barracks Board within {@link #SEARCH_RADIUS} blocks, or null. */
    @Nullable
    public static BlockPos findNear(ServerLevel level, BlockPos around) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(around.offset(-SEARCH_RADIUS, -SEARCH_RADIUS / 2, -SEARCH_RADIUS),
                around.offset(SEARCH_RADIUS, SEARCH_RADIUS / 2, SEARCH_RADIUS))) {
            if (level.getBlockState(pos).is(TdRegistries.BARRACKS.get())) {
                double dist = pos.distSqr(around);
                if (dist < bestDist) {
                    bestDist = dist;
                    best = pos.immutable();
                }
            }
        }
        return best;
    }
}
