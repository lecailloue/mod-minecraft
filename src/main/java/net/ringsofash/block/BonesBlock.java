package net.ringsofash.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Les ossements : cranes, cages thoraciques, bouts d'os, squelettes entiers.
 * Tous se posent dans la direction du joueur et se noient sans disparaitre,
 * pour qu'on puisse en joncher le fond d'une riviere ou d'une taniere humide.
 *
 * La forme est donnee au constructeur : un crane n'arrete pas les pas comme
 * une cage thoracique, et aucun ne doit remplir le bloc entier.
 */
public class BonesBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
    public static final com.mojang.serialization.MapCodec<BonesBlock> CODEC = simpleCodec(
            p -> new BonesBlock(p, 16, 4, 16));
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    private final VoxelShape nord, est, sud, ouest;

    /**
     * @param large emprise en largeur, en seiziemes de bloc
     * @param haut  hauteur, en seiziemes
     * @param long_ emprise en profondeur, en seiziemes
     */
    public BonesBlock(Properties p, int large, int haut, int long_) {
        super(p);
        double mx = (16 - large) / 2.0, mz = (16 - long_) / 2.0;
        nord = Shapes.box(mx / 16, 0, mz / 16, (16 - mx) / 16, haut / 16.0, (16 - mz) / 16);
        sud = nord;
        est = Shapes.box(mz / 16, 0, mx / 16, (16 - mz) / 16, haut / 16.0, (16 - mx) / 16);
        ouest = est;
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) {
        b.add(FACING, WATERLOGGED);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, net.minecraft.core.BlockPos pos, CollisionContext c) {
        return switch (s.getValue(FACING)) {
            case EAST -> est;
            case WEST -> ouest;
            case SOUTH -> sud;
            default -> nord;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        boolean eau = c.getLevel().getFluidState(c.getClickedPos()).getType() == Fluids.WATER;
        return defaultBlockState()
                .setValue(FACING, c.getHorizontalDirection().getOpposite())
                .setValue(WATERLOGGED, eau);
    }

    @Override
    public FluidState getFluidState(BlockState s) {
        return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }

    @Override
    public BlockState rotate(BlockState s, Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }

    @Override
    public BlockState mirror(BlockState s, Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }

    @Override
    protected boolean propagatesSkylightDown(BlockState s, BlockGetter l, net.minecraft.core.BlockPos p) { return true; }
}
