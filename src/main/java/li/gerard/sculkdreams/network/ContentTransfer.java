package li.gerard.sculkdreams.network;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

final class ContentTransfer {
    private ContentTransfer() {
    }

    static void carryOver(Collection<FluidNetwork> replaced, Collection<FluidNetwork> created) {
        Long2ObjectMap<SegmentNode> oldSegments = new Long2ObjectOpenHashMap<>();
        Long2ObjectMap<StorageNode> oldTanks = new Long2ObjectOpenHashMap<>();
        for (FluidNetwork network : replaced) {
            for (Node node : network.nodes()) {
                if (node instanceof SegmentNode segment) {
                    oldSegments.put(segment.position(), segment);
                } else if (node instanceof StorageNode tank) {
                    oldTanks.put(tank.position(), tank);
                }
            }
        }

        List<SegmentNode> changedSegments = new ArrayList<>();
        int changedBlockCount = 0;
        for (FluidNetwork network : created) {
            for (Node node : network.nodes()) {
                if (node instanceof StorageNode tank) {
                    StorageNode previous = oldTanks.get(tank.position());
                    if (previous != null) {
                        tank.contents().add(previous.contents());
                    }
                } else if (node instanceof SegmentNode segment) {
                    SegmentNode previous = oldSegments.get(segment.position());
                    if (previous != null && Arrays.equals(previous.blocks(), segment.blocks())) {
                        segment.contents().add(previous.contents());
                        oldSegments.remove(segment.position());
                    } else {
                        changedSegments.add(segment);
                        changedBlockCount += segment.blockCount();
                    }
                }
            }
        }

        Parcel pool = new Parcel();
        for (SegmentNode leftover : oldSegments.values()) {
            pool.add(leftover.contents());
        }
        if (pool.isEmpty() || changedSegments.isEmpty()) {
            return;
        }
        for (SegmentNode segment : changedSegments) {
            double share = pool.volume() * segment.blockCount() / changedBlockCount;
            segment.contents().add(share, pool.composition());
        }
    }
}
