package dev.linkersee.blackhole.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The code a locked door answers to, or the one a note gives away. */
public final class LabData extends BlockEntity {
    private int code;

    LabData(BlockPos pos, BlockState state) {
        super(LabGear.DATA, pos, state);
    }

    public int code() {
        return code;
    }

    void setCode(int code) {
        this.code = code;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("code", code);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        code = input.getIntOr("code", 0);
    }
}
