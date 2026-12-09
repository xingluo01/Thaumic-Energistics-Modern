package com.xingluo.thaumicenergistics_modern.addons.networkscanner;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * 「已扫描名单」：这台机器已经处理过的物品种类，无上限。
 *
 * <p>签名由物品 id 加组件补丁的哈希拼成。只记 id 不够——魔力水晶这类物品的要素在组件里，
 * 同 id 不同要素是同一件物品的不同面，把「元始魔力水晶」认成「风之水晶」会让另一半永远学不到；
 * 存整份组件又太占地方，所以取哈希：碰撞的最坏结果是少扫一种变体，不影响正确性。</p>
 *
 * <p>名单只是省事的缓存：真正决定「还有没有可学」的是扫描器自己的判定
 * （{@code ScanningManager.isStillScannable}），所以名单再长也不会改变结果，只是跳过重复抽样。</p>
 */
final class ScannerLedger {

    private static final String TAG_ENTRIES = "Scanned";

    private final Set<String> entries = new LinkedHashSet<>();

    /** 物品种类的签名：无组件就是物品 id，有组件再拼组件补丁的哈希。 */
    static String signature(ItemStack stack) {
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        var patch = stack.getComponentsPatch();
        return patch.isEmpty() ? id : id + "#" + Integer.toHexString(patch.hashCode());
    }

    boolean contains(String signature) {
        return entries.contains(signature);
    }

    /** @return 是否是新记入的一项 */
    boolean add(String signature) {
        return entries.add(signature);
    }

    int size() {
        return entries.size();
    }

    /**
     * 名单里出现过的物品 id（去掉组件哈希尾巴）。
     *
     * <p>签名按「id#组件哈希」存，统计「认识多少种物品」时只该按 id 算：同一件物品的两种组件变体
     * 算一种。这里也用来和玩家自己扫过的记录合并去重。</p>
     */
    Set<String> itemIds() {
        Set<String> ids = new LinkedHashSet<>();
        for (String entry : entries) {
            int hash = entry.indexOf('#');
            ids.add(hash < 0 ? entry : entry.substring(0, hash));
        }
        return ids;
    }

    void write(CompoundTag tag) {
        ListTag list = new ListTag();
        for (String entry : entries) {
            list.add(StringTag.valueOf(entry));
        }
        tag.put(TAG_ENTRIES, list);
    }

    void read(CompoundTag tag) {
        entries.clear();
        ListTag list = tag.getList(TAG_ENTRIES, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            entries.add(list.getString(i));
        }
    }
}
