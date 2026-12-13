package reobf.proghatches.item;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/**
 * Persistent pattern storage of the pattern cut tool.
 * <p>
 * Patterns are kept as one-item stacks: stacked patterns would make the tool's content
 * ambiguous and no pattern container accepts stacks larger than one anyway. The schema tag
 * follows the pattern generator's guard against stale item data.
 */
public final class PatternCutToolStorage {

    public static final String ROOT_TAG = "PHPatternCutTool";
    public static final int CURRENT_SCHEMA = 1;

    private static final String SCHEMA = "schema";
    private static final String PATTERNS = "patterns";
    private static final int COMPOUND_TAG = 10;

    private PatternCutToolStorage() {}

    public static List<ItemStack> load(ItemStack tool) {
        NBTTagCompound root = root(tool, false);
        if (root == null) return new ArrayList<>();
        NBTTagList list = root.getTagList(PATTERNS, COMPOUND_TAG);
        List<ItemStack> patterns = new ArrayList<>(list.tagCount());
        for (int i = 0; i < list.tagCount(); i++) {
            ItemStack pattern = ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
            if (pattern == null) continue;
            pattern.stackSize = 1;
            patterns.add(pattern);
        }
        return patterns;
    }

    public static int count(ItemStack tool) {
        NBTTagCompound root = root(tool, false);
        if (root == null) return 0;
        return root.getTagList(PATTERNS, COMPOUND_TAG)
            .tagCount();
    }

    public static void save(ItemStack tool, List<ItemStack> patterns) {
        if (tool == null) return;
        NBTTagCompound root = root(tool, true);
        root.setInteger(SCHEMA, CURRENT_SCHEMA);
        NBTTagList list = new NBTTagList();
        if (patterns != null) {
            for (ItemStack pattern : patterns) {
                if (pattern == null) continue;
                ItemStack copy = pattern.copy();
                copy.stackSize = 1;
                list.appendTag(copy.writeToNBT(new NBTTagCompound()));
            }
        }
        root.setTag(PATTERNS, list);
    }

    private static NBTTagCompound root(ItemStack tool, boolean create) {
        if (tool == null) return null;
        NBTTagCompound tag = tool.getTagCompound();
        if (tag == null) {
            if (!create) return null;
            tag = new NBTTagCompound();
            tool.setTagCompound(tag);
        }
        NBTTagCompound root = tag.getCompoundTag(ROOT_TAG);
        if (root == null || root.hasNoTags()) {
            if (!create) return null;
            root = new NBTTagCompound();
            tag.setTag(ROOT_TAG, root);
        }
        if (root.getInteger(SCHEMA) != CURRENT_SCHEMA) {
            if (!create) return null;
            root = new NBTTagCompound();
            tag.setTag(ROOT_TAG, root);
        }
        return root;
    }
}
