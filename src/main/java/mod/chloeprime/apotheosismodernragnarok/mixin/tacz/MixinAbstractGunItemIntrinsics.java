package mod.chloeprime.apotheosismodernragnarok.mixin.tacz;

import com.tacz.guns.api.item.gun.AbstractGunItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Intrinsic;
import org.spongepowered.asm.mixin.Mixin;

import javax.annotation.ParametersAreNonnullByDefault;

@Mixin(value = AbstractGunItem.class, remap = false, priority = 0)
public class MixinAbstractGunItemIntrinsics extends Item {
    @Intrinsic
    @Override
    @ParametersAreNonnullByDefault
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        super.inventoryTick(stack, level, entity, slotId, isSelected);
    }

    public MixinAbstractGunItemIntrinsics(Properties pProperties) {
        super(pProperties);
    }
}
