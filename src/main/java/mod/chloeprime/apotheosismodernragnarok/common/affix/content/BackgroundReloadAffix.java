package mod.chloeprime.apotheosismodernragnarok.common.affix.content;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunDrawEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import dev.shadowsoffire.apotheosis.adventure.affix.Affix;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.adventure.affix.AffixType;
import dev.shadowsoffire.apotheosis.adventure.loot.LootCategory;
import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.bonus.GemBonus;
import dev.shadowsoffire.placebo.util.StepFunction;
import mod.chloeprime.apotheosismodernragnarok.ApotheosisModernRagnarok;
import mod.chloeprime.apotheosismodernragnarok.common.ModContent;
import mod.chloeprime.apotheosismodernragnarok.common.affix.framework.AbstractAffix;
import mod.chloeprime.apotheosismodernragnarok.common.affix.framework.AbstractValuedAffix;
import mod.chloeprime.apotheosismodernragnarok.common.affix.framework.GunAffix;
import mod.chloeprime.gunsmithlib.api.util.GunInfo;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * 后台装填。
 * <p>
 * 为减少计算量，装填有 10tick 帧规则，因此实际等待时间会有少许误差。
 * <p>
 * 类型名 apotheosis_modern_ragnarok:background_reload
 * 实例名 apotheosis_modern_ragnarok:all_gun/special/background_reload
 */
@Mod.EventBusSubscriber
public class BackgroundReloadAffix extends AbstractValuedAffix implements GunAffix {
    public static final int TICK_PERIOD = 10;
    public static final String DATA_KEY = ApotheosisModernRagnarok.loc("background_reload_eta").toString();

    public static final Supplier<Codec<BackgroundReloadAffix>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.create(builder -> builder
            .group(
                    LootCategory.SET_CODEC.fieldOf("types").forGetter(AbstractAffix::getApplicableCategories),
                    GemBonus.VALUES_CODEC.fieldOf("values").forGetter(AbstractValuedAffix::getValues))
            .apply(builder, BackgroundReloadAffix::new)));

    public BackgroundReloadAffix(
            Set<LootCategory> categories,
            Map<LootRarity, StepFunction> values
    ) {
        super(AffixType.ABILITY, categories, values);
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
    public MutableComponent getDescription(ItemStack stack, LootRarity rarity, float level) {
        var rate = getValue(stack, rarity, level) / 20.0;
        return Component.translatable(desc(), fmt(rate)).withStyle(Style.EMPTY.withColor(ChatFormatting.YELLOW));
    }

    @Override
    public Component getAugmentingText(ItemStack stack, LootRarity rarity, float level) {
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

    public static void onInventoryTick(ItemStack stack, Level level, Player player, int salt) {
        if (player.level().isClientSide()) {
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

    private static final Map<Entity, ItemStack> PREV_GUN_CACHE = new WeakHashMap<>();

    @SubscribeEvent
    public static void onGunPutAway(GunDrawEvent event) {
        var shooter = event.getEntity();
        if (shooter == null || shooter.level().isClientSide()) {
            return;
        }

        // 清空拔出枪械的自动装填时间
        var currGun = event.getCurrentGunItem();
        clearRefillTime(currGun);

        var prevItem = event.getPreviousGunItem();
        var prevGunCache = PREV_GUN_CACHE.getOrDefault(shooter, ItemStack.EMPTY);
        PREV_GUN_CACHE.put(shooter, currGun);

        ItemStack prevGun;
        // 有时切枪时 event.getPreviousGunItem() 和 currGun 会是同一个物品，如果这里不写得这么复杂就会造成主手持枪时依旧能自动装填的 bug
        if (currGun == prevItem || (currGun.isEmpty() && prevItem.isEmpty())) {
            var carried = shooter instanceof Player player ? player.containerMenu.getCarried() : ItemStack.EMPTY;
            if (IGun.getIGunOrNull(carried) != null) {
                prevGun = carried;
            } else {
                prevGun = shooter.getCapability(ForgeCapabilities.ITEM_HANDLER, null)
                        .resolve().stream()
                        .flatMap(itemHandler -> IntStream.range(0, itemHandler.getSlots()).mapToObj(itemHandler::getStackInSlot))
                        .filter(stack -> ItemStack.isSameItemSameTags(stack, prevGunCache))
                        .findFirst()
                        .orElse(ItemStack.EMPTY);
            }
        } else {
            prevGun = event.getPreviousGunItem();
        }
        if (prevGun == currGun || IGun.getIGunOrNull(prevGun) == null) {
            return;
        }
        long now = Optional.ofNullable(ServerLifecycleHooks.getCurrentServer())
                .map(MinecraftServer::overworld)
                .map(Level::getGameTime)
                .orElse(-1L);
        if (now < 0) {
            return;
        }
        AffixHelper.getAffixes(prevGun).forEach((holder, instance) -> {
            if (!(holder.getOptional().orElse(null) instanceof BackgroundReloadAffix affix)) {
                return;
            }
            int delay = (int) Math.round(affix.getValue(prevGun, instance));
            setRefillTime(prevGun, now + delay);
        });
    }

    private static long getRefillTime(ItemStack stack) {
        return Optional.ofNullable(stack.hasTag() ? stack.getTag() : null)
                .filter(tag -> tag.contains(DATA_KEY))
                .map(tag -> tag.getLong(DATA_KEY))
                .orElse(Long.MAX_VALUE);
    }

    private static void setRefillTime(ItemStack stack, long value) {
        stack.getOrCreateTag().putLong(DATA_KEY, value);
    }

    private static void clearRefillTime(ItemStack stack) {
        Optional
                .ofNullable(stack.hasTag() ? stack.getTag() : null)
                .ifPresent(tag -> tag.remove(DATA_KEY));
    }
}
