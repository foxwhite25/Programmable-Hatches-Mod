package reobf.proghatches.item;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

/**
 * Persistent pattern storage of the pattern cut tool.
 * <p>
 * Patterns are kept as one-item stacks: stacked patterns would make the tool's content
 * ambiguous and no pattern container accepts stacks larger than one anyway. The schema tag
 * follows the pattern generator's guard against stale item data.
 * <p>
 * The list is stored as one compressed {@code NBTTagByteArray} instead of a large
 * {@code NBTTagList}, so tooltip mods deep-copying the hovered stack only clone one array.
 * The cached count keeps the tooltip O(1).
 */
public final class PatternCutToolStorage {

    public static final String ROOT_TAG = "PHPatternCutTool";
    public static final int CURRENT_SCHEMA = 1;

    private static final String SCHEMA = "schema";
    private static final String PATTERNS = "patterns";
    private static final String COUNT = "count";
    private static final int COMPOUND_TAG = 10;

    private PatternCutToolStorage() {}

    public static List<ItemStack> load(ItemStack tool) {
        NBTTagCompound root = root(tool, false);
        if (root == null) return new ArrayList<>();
        byte[] blob = root.getByteArray(PATTERNS);
        if (blob.length == 0) return new ArrayList<>();
        try {
            NBTTagCompound payload = CompressedStreamTools.readCompressed(new ByteArrayInputStream(blob));
            NBTTagList list = payload.getTagList(PATTERNS, COMPOUND_TAG);
            List<ItemStack> patterns = new ArrayList<>(list.tagCount());
            for (int i = 0; i < list.tagCount(); i++) {
                ItemStack pattern = ItemStack.loadItemStackFromNBT(list.getCompoundTagAt(i));
                if (pattern == null) continue;
                pattern.stackSize = 1;
                patterns.add(pattern);
            }
            return patterns;
        } catch (IOException | RuntimeException e) {
            return new ArrayList<>();
        }
    }

    public static int count(ItemStack tool) {
        NBTTagCompound root = root(tool, false);
        if (root == null) return 0;
        return root.getInteger(COUNT);
    }

    public static void save(ItemStack tool, List<ItemStack> patterns) {
        if (tool == null) return;
        NBTTagList list = new NBTTagList();
        if (patterns != null) {
            for (ItemStack pattern : patterns) {
                if (pattern == null) continue;
                ItemStack copy = pattern.copy();
                copy.stackSize = 1;
                list.appendTag(copy.writeToNBT(new NBTTagCompound()));
            }
        }
        NBTTagCompound payload = new NBTTagCompound();
        payload.setTag(PATTERNS, list);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            CompressedStreamTools.writeCompressed(payload, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        NBTTagCompound root = root(tool, true);
        root.setInteger(SCHEMA, CURRENT_SCHEMA);
        root.setInteger(COUNT, list.tagCount());
        root.setByteArray(PATTERNS, out.toByteArray());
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
