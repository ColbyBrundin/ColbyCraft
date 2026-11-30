package com.colbycraft.test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;

/** Groups ore blocks into veins. Blocks that touch, even at a corner, are one vein. */
public final class OreVeins {
	private OreVeins() {
	}

	public static List<Integer> sizes(Set<BlockPos> ores) {
		Set<BlockPos> left = new HashSet<>(ores);
		List<Integer> sizes = new ArrayList<>();
		while (!left.isEmpty()) {
			Deque<BlockPos> queue = new ArrayDeque<>();
			BlockPos first = left.iterator().next();
			left.remove(first);
			queue.add(first);
			int size = 0;
			while (!queue.isEmpty()) {
				BlockPos p = queue.poll();
				size++;
				for (BlockPos near : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
					BlockPos key = near.immutable();
					if (left.remove(key)) queue.add(key);
				}
			}
			sizes.add(size);
		}
		return sizes;
	}
}
