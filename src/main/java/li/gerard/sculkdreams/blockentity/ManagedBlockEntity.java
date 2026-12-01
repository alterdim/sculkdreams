package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.holder.blockentity.ISyncPersistRPCBlockEntity;
import com.lowdragmc.lowdraglib2.syncdata.storage.FieldManagedStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class ManagedBlockEntity extends BlockEntity implements ISyncPersistRPCBlockEntity {
    private final FieldManagedStorage syncStorage = new FieldManagedStorage(this);

    protected ManagedBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public FieldManagedStorage getSyncStorage() {
        return syncStorage;
    }

    public abstract ModularUI createUI(BlockUIMenuType.BlockUIHolder holder);

    protected boolean isClientSide() {
        return level != null && level.isClientSide();
    }
}
