package dev.automatedchiseling.variant;

import java.util.List;

import net.minecraft.world.item.Item;

/**
 * A chisel group: blocks one tool can turn into one another, in its mod's own order. {@code key} is unique across every
 * source ("source:name") and is what a machine saves its choice under. {@code oneWay}: only the first member converts
 * (into each of the others), as with stonecutter and woodcutter recipes; otherwise any member converts into any other.
 */
public record Group(String key, String source, List<Item> members, boolean oneWay) {
    public Group {
        members = List.copyOf(members);
    }

    /** Whether {@code item} can be put in to make something of this group. */
    public boolean takes(Item item) {
        return this.oneWay ? !this.members.isEmpty() && dev.automatedchiseling.legacy.J21.first(this.members) == item : this.members.contains(item);
    }

    /** Whether {@code from} can be made into {@code to} here. */
    public boolean converts(Item from, Item to) {
        return takes(from) && this.members.contains(to) && (!this.oneWay || to != from);
    }

    /** The block a list shows this group by. */
    public Item icon() {
        return dev.automatedchiseling.legacy.J21.first(this.members);
    }
}
