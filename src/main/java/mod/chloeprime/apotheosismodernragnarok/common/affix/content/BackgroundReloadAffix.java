package mod.chloeprime.apotheosismodernragnarok.common.affix.content;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunDrawEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import dev.shadowsoffire.apotheosis.affix.*;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.placebo.util.StepFunction;
import mod.chloeprime.apotheosismodernragnarok.common.ModContent;
import mod.chloeprime.apotheosismodernragnarok.common.affix.framework.AbstractAffix;
import mod.chloeprime.apotheosismodernragnarok.common.affix.framework.AbstractValuedAffix;
import mod.chloeprime.apotheosismodernragnarok.common.affix.framework.GunAffix;
import mod.chloeprime.gunsmithlib.api.util.GunInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 后台装填。
 * <p>
 * 为减少计算量，装填有 10tick 帧规则，因此实际等待时间会有少许误差。
 * <p>
 * 类型名 apotheosis_modern_ragnarok:background_reload
 * 实例名 apotheosis_modern_ragnarok:all_gun/special/background_reload
 */
@EventBusSubscriber
public class BackgroundReloadAffix extends AbstractValuedAffix implements GunAffix {
    public static final int TICK_PERIOD = 10;
    public static final Supplier<DataComponentType<Long>> DATA_KEY = ModContent.SinceMC1211.ItemComponents.BACKGROUND_RELOAD_ETA;

    public static final Supplier<Codec<BackgroundReloadAffix>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.create(builder -> builder
            .group(
                    affixDef(),
                    LootCategory.SET_CODEC.fieldOf("types").forGetter(AbstractAffix::getApplicableCategories),
                    LootRarity.mapCodec(StepFunction.CODEC).fieldOf("values").forGetter(AbstractValuedAffix::getValues))
            .apply(builder, BackgroundReloadAffix::new)));

    public BackgroundReloadAffix(
            AffixDefinition def,
            Set<LootCategory> categories,
            Map<LootRarity, StepFunction> values
    ) {
        super(def, categories, values);
    }

    @Override
    public Codec<? extends Affix> getCodec() {
        return CODEC.get();
    }

    @Override
    public boolean canApplyTo(ItemStack stack, LootCategory category, LootRarity rarity) {
        return super.canApplyTo(stack, category, rarity) && !isUsingInventoryAmmo(stack);
    }

    @Override
    public MutableComponent getDescription(AffixInstance affixInstance, AttributeTooltipContext ctx) {
        var stack = affixInstance.stack();
        var rarity = affixInstance.getRarity();
        float level = affixInstance.level();
        var rate = getValue(stack, rarity, level) / 20.0;
        return Component.translatable(desc(), fmt(rate)).withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW));
    }

    @Override
    public Component getAugmentingText(AffixInstance affixInstance, AttributeTooltipContext ctx) {
        var stack = affixInstance.stack();
        var rarity = affixInstance.getRarity();
        float level = affixInstance.level();
        var rate = getValue(stack, rarity, level) / 20.0;
        var min = getValue(stack, rarity, 0) / 20.0;
        var max = getValue(stack, rarity, 1) / 20.0;
        return Component.translatable(desc(), fmtAugmenting(rate, min, max)).withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW));
    }

    private static boolean isUsingInventoryAmmo(ItemStack stack) {
        return GunInfo.of(stack)
                .filter(gi -> gi.gunItem().useInventoryAmmo(gi.gunStack()))
                .isPresent();
    }

    public static void onInventoryTick(ItemStack stack, Level level, Entity entity, int salt) {
        if (entity.level().isClientSide() || !(entity instanceof LivingEntity player)) {
            return;
        }
        // 每秒计算一次，每个玩家单独加盐以分散计算时机
        var now = level.getGameTime();
        if ((now + salt) % TICK_PERIOD != 0) {
            return;
        }
        var gun = GunInfo.of(stack).orElse(null);
        if (gun == null) {
            return;
        }
        // 检查是否携带该类 Affix
        int delay = -1;
        for (var kvp : AffixHelper.getAffixes(stack).entrySet()) {
            var holder = kvp.getKey();
            var instance = kvp.getValue();
            if (holder.getOptional().orElse(null) instanceof BackgroundReloadAffix affix) {
                delay = (int) Math.round(affix.getValue(stack, instance));
                break;
            }
        }
        if (delay < 0) {
            return;
        }
        // 如果主手持有该武器且带有当前类型的词条，那么跳过装填，直接刷新装填时间。
        if (stack == player.getMainHandItem()) {
            setRefillTime(stack, now + delay);
            return;
        }
        // 检查时候是否未到
        if (now < getRefillTime(stack)) {
            return;
        }
        if (doRefill(player, gun)) {
            player.level().playSound(null, player, ModContent.Sounds.BACKGROUND_RELOAD.get(), player.getSoundSource(), 1.0F, 1.0F);
        }
        setRefillTime(stack, now + delay);
    }

    private static boolean doRefill(LivingEntity shooter, GunInfo gun) {
        if (gun.gunItem().useInventoryAmmo(gun.gunStack())) {
            return false;
        }
        if (gun.getTotalAmmo() == gun.getTotalMagazineSize()) {
            return false;
        }
        var cost = switch (gun.index().getGunData().getReloadData().getType()) {
            case FUEL -> -1;
            case INVENTORY -> -2;
            default -> gun.getTotalMagazineSize() - gun.getTotalAmmo();
        };
        if (cost == -2) {
            return false;
        }
        var api = new ModernKineticGunScriptAPI();
        api.setShooter(shooter);
        api.setDataHolder(IGunOperator.fromLivingEntity(shooter).getDataHolder());
        api.setItemStack(gun.gunStack());
        var taken = api.isReloadingNeedConsumeAmmo()
                ? api.consumeAmmoFromPlayer(Math.abs(cost))
                : Math.abs(cost);
        if (taken <= 0) {
            return false;
        }
        if (cost < 0) {
            gun.setTotalAmmo(gun.getTotalMagazineSize());
        } else {
            gun.setTotalAmmo(gun.getTotalAmmo() + taken);
        }
        return true;
    }

    @SubscribeEvent
    public static void onGunPutAway(GunDrawEvent event) {
        if (event.getEntity() == null || event.getEntity().level().isClientSide()) {
            return;
        }

        var prevGun = event.getPreviousGunItem();
        if (IGun.getIGunOrNull(prevGun) == null) {
            return;
        }
        long now = Optional.ofNullable(ServerLifecycleHooks.getCurrentServer())
                .map(MinecraftServer::overworld)
                .map(Level::getGameTime)
                .orElse(-1L);
        if (now < 0) {
            return;
        }
        var any = new boolean[]{false};
        AffixHelper.getAffixes(prevGun).forEach((holder, instance) -> {
            if (!(holder.getOptional().orElse(null) instanceof BackgroundReloadAffix affix)) {
                return;
            }
            int delay = (int) Math.round(affix.getValue(prevGun, instance));
            setRefillTime(prevGun, now + delay);
            any[0] = true;
        });
        if (!any[0]) {
            clearRefillTime(prevGun);
        }
    }

    private static long getRefillTime(ItemStack stack) {
        return stack.getOrDefault(DATA_KEY, Long.MAX_VALUE);
    }

    private static void setRefillTime(ItemStack stack, long value) {
        stack.set(DATA_KEY, value);
    }

    private static void clearRefillTime(ItemStack stack) {
        stack.remove(DATA_KEY);
    }
}
