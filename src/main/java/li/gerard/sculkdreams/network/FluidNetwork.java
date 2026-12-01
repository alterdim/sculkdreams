package li.gerard.sculkdreams.network;

import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import li.gerard.sculkdreams.data.Weather;
import li.gerard.sculkdreams.unit.UnitRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class FluidNetwork {
    private static final double MINIMUM_FLOW = 1.0E-9;
    private static final int STAMP_RESET_THRESHOLD = Integer.MAX_VALUE - 8;

    private final int id;
    private final Node[] nodes;
    private final PumpNode[] pumps;
    private final IntakeNode[] intakes;
    private final Node[] viewedNodes;
    private final UnitRuntime[] units;
    private final Long2IntMap nodeByPosition;
    private final LongSet chunks;
    private final LongSet awaitedChunks;
    private final int[] passageVisit;
    private final int[] terminalVisit;
    private final Parcel transfer = new Parcel();
    private final List<InstrumentProbe> probes = new ArrayList<>();
    private final List<Node> probedNodes = new ArrayList<>();
    private final List<UnitRuntime> probedUnits = new ArrayList<>();
    private boolean complete;
    private int stamp;
    private long stepCount;

    FluidNetwork(int id, Node[] nodes, Long2IntMap nodeByPosition, LongSet chunks, LongSet awaitedChunks, NetworkSettings settings) {
        this.id = id;
        this.nodes = nodes;
        this.nodeByPosition = nodeByPosition;
        this.chunks = chunks;
        this.awaitedChunks = awaitedChunks;
        this.complete = awaitedChunks.isEmpty();
        this.pumps = Arrays.stream(nodes).filter(PumpNode.class::isInstance).map(PumpNode.class::cast).toArray(PumpNode[]::new);
        this.intakes = Arrays.stream(nodes).filter(IntakeNode.class::isInstance).map(IntakeNode.class::cast).toArray(IntakeNode[]::new);
        this.viewedNodes = Arrays.stream(nodes).filter(Node::hasView).toArray(Node[]::new);
        this.units = Arrays.stream(nodes).filter(UnitPortNode.class::isInstance)
                .map(node -> ((UnitPortNode) node).unit()).distinct().toArray(UnitRuntime[]::new);
        this.passageVisit = new int[nodes.length];
        this.terminalVisit = new int[nodes.length];
        for (PumpNode pump : pumps) {
            pump.upstream = new FlowTree(nodes.length);
            pump.downstream = new FlowTree(nodes.length);
        }
        for (Node node : nodes) {
            node.applySettings(settings);
        }
    }

    public int id() {
        return id;
    }

    public boolean isComplete() {
        return complete;
    }

    public long stepCount() {
        return stepCount;
    }

    public List<Node> nodes() {
        return Collections.unmodifiableList(Arrays.asList(nodes));
    }

    public Node nodeAt(BlockPos pos) {
        return nodeAt(pos.asLong());
    }

    Node nodeAt(long position) {
        int index = nodeByPosition.get(position);
        return index >= 0 ? nodes[index] : null;
    }

    UnitRuntime unitControlledAt(BlockPos controllerPos) {
        for (UnitRuntime unit : units) {
            if (unit.controllerPos().equals(controllerPos)) {
                return unit;
            }
        }
        return null;
    }

    LongSet positions() {
        return nodeByPosition.keySet();
    }

    LongSet chunks() {
        return chunks;
    }

    LongSet awaitedChunks() {
        return awaitedChunks;
    }

    void awaitChunk(long chunk) {
        awaitedChunks.add(chunk);
        complete = false;
    }

    void clearProbes() {
        probes.clear();
        probedNodes.clear();
        probedUnits.clear();
    }

    void attachProbe(InstrumentProbe probe, Node node, UnitRuntime unit) {
        probes.add(probe);
        probedNodes.add(node);
        probedUnits.add(unit);
    }

    boolean step(ServerLevel level, NetworkSettings settings) {
        stepCount++;
        for (Node node : nodes) {
            node.beginStep(settings);
        }
        Weather weather = Weather.of(level);
        for (IntakeNode intake : intakes) {
            intake.refreshComposition(weather);
        }
        for (PumpNode pump : pumps) {
            plan(pump, settings);
        }
        boolean moved = false;
        for (PumpNode pump : pumps) {
            if (pump.plannedFlow > MINIMUM_FLOW) {
                transport(pump);
                moved |= pump.movedThisStep() > 0.0;
            }
        }
        for (UnitRuntime unit : units) {
            unit.operate();
        }
        for (int index = 0; index < probes.size(); index++) {
            Node node = probedNodes.get(index);
            InstrumentProbe probe = probes.get(index);
            probe.accept(node != null ? node.read(probe.quantity()) : probedUnits.get(index).read(probe.quantity()));
        }
        for (Node node : viewedNodes) {
            node.publish();
        }
        return moved;
    }

    private void plan(PumpNode pump, NetworkSettings settings) {
        double rate = pump.rate(settings);
        if (rate <= MINIMUM_FLOW) {
            return;
        }
        if (stamp > STAMP_RESET_THRESHOLD) {
            Arrays.fill(passageVisit, 0);
            Arrays.fill(terminalVisit, 0);
            stamp = 0;
        }
        int passageStamp = ++stamp;
        passageVisit[pump.index] = passageStamp;

        grow(pump.upstream, pump, pump.inlet, true, passageStamp, ++stamp);
        double supply = measure(pump.upstream, true);
        if (supply <= MINIMUM_FLOW) {
            return;
        }
        grow(pump.downstream, pump, pump.outlet, false, passageStamp, ++stamp);
        double demand = measure(pump.downstream, false);
        double flow = Math.min(rate, Math.min(supply, demand));
        if (flow <= MINIMUM_FLOW) {
            return;
        }
        pump.plannedFlow = flow;
        distribute(pump.upstream, flow, true);
        distribute(pump.downstream, flow, false);
    }

    private void grow(FlowTree tree, PumpNode pump, int root, boolean againstFlow, int passageStamp, int terminalStamp) {
        tree.size = 0;
        if (root < 0) {
            return;
        }
        enter(tree, root, pump.index, -1, againstFlow, passageStamp, terminalStamp);
        for (int slot = 0; slot < tree.size; slot++) {
            int nodeIndex = tree.order[slot];
            Node node = nodes[nodeIndex];
            tree.childStart[slot] = tree.size;
            if (!node.isTerminal()) {
                int cameFrom = tree.cameFrom[slot];
                if (node instanceof PumpNode through) {
                    int next = againstFlow ? through.inlet : through.outlet;
                    if (next >= 0) {
                        enter(tree, next, nodeIndex, slot, againstFlow, passageStamp, terminalStamp);
                    }
                } else if (node instanceof UnitPortNode port && !port.isSibling(cameFrom)) {
                    if (port.unit().isOperational()) {
                        for (int sibling : port.siblings) {
                            UnitPortNode other = (UnitPortNode) nodes[sibling];
                            boolean connected = againstFlow ? other.role().feeds(port.role()) : port.role().feeds(other.role());
                            if (connected) {
                                enter(tree, sibling, nodeIndex, slot, againstFlow, passageStamp, terminalStamp);
                            }
                        }
                    }
                } else {
                    for (int next : node.neighbours) {
                        if (next != cameFrom) {
                            enter(tree, next, nodeIndex, slot, againstFlow, passageStamp, terminalStamp);
                        }
                    }
                }
            }
            tree.childCount[slot] = tree.size - tree.childStart[slot];
        }
    }

    private void enter(FlowTree tree, int nodeIndex, int fromNode, int parentSlot, boolean againstFlow, int passageStamp, int terminalStamp) {
        Node node = nodes[nodeIndex];
        if (node.isTerminal()) {
            if (terminalVisit[nodeIndex] == terminalStamp) {
                return;
            }
            terminalVisit[nodeIndex] = terminalStamp;
        } else {
            if (passageVisit[nodeIndex] == passageStamp || !node.isOpen()) {
                return;
            }
            if (node instanceof PumpNode through && (againstFlow ? through.outlet : through.inlet) != fromNode) {
                return;
            }
            passageVisit[nodeIndex] = passageStamp;
        }
        tree.append(nodeIndex, fromNode, parentSlot);
    }

    private static boolean isUnitEntry(UnitPortNode port, int cameFrom, boolean againstFlow) {
        return againstFlow == port.isSibling(cameFrom);
    }

    private double measure(FlowTree tree, boolean againstFlow) {
        for (int slot = tree.size - 1; slot >= 0; slot--) {
            Node node = nodes[tree.order[slot]];
            if (node.isTerminal()) {
                double room = againstFlow ? node.available() - node.plannedOut : node.free() - node.plannedIn;
                tree.capacity[slot] = Math.max(room, 0.0);
                tree.weight[slot] = 1.0;
            } else {
                int start = tree.childStart[slot];
                int count = tree.childCount[slot];
                double reachable = 0.0;
                for (int child = start; child < start + count; child++) {
                    reachable += tree.capacity[child];
                }
                if (node instanceof UnitPortNode port && isUnitEntry(port, tree.cameFrom[slot], againstFlow)) {
                    double limit = port.unit().flowCap(port.role()) - port.plannedThrough;
                    reachable = Math.min(reachable, Math.max(limit, 0.0));
                }
                tree.capacity[slot] = reachable;
                tree.weight[slot] = node.splitWeight() * (count == 1 ? tree.weight[start] : 1.0);
            }
        }
        return tree.size > 0 ? tree.capacity[0] : 0.0;
    }

    private void distribute(FlowTree tree, double volume, boolean againstFlow) {
        tree.flow[0] = volume;
        for (int slot = 0; slot < tree.size; slot++) {
            Node node = nodes[tree.order[slot]];
            double assigned = tree.flow[slot];
            if (node.isTerminal()) {
                if (againstFlow) {
                    node.plannedOut += assigned;
                } else {
                    node.plannedIn += assigned;
                }
            } else {
                if (!(node instanceof UnitPortNode port) || isUnitEntry(port, tree.cameFrom[slot], againstFlow)) {
                    node.plannedThrough += assigned;
                }
                split(tree, tree.childStart[slot], tree.childCount[slot], assigned);
            }
        }
    }

    private static void split(FlowTree tree, int start, int count, double volume) {
        int end = start + count;
        for (int child = start; child < end; child++) {
            tree.flow[child] = tree.capacity[child] > 0.0 && tree.weight[child] > 0.0 ? -1.0 : 0.0;
        }
        double remaining = volume;
        while (remaining > 0.0) {
            double weightSum = 0.0;
            for (int child = start; child < end; child++) {
                if (tree.flow[child] < 0.0) {
                    weightSum += tree.weight[child];
                }
            }
            if (weightSum <= 0.0) {
                return;
            }
            double perWeight = remaining / weightSum;
            double taken = 0.0;
            boolean anyCapped = false;
            for (int child = start; child < end; child++) {
                if (tree.flow[child] < 0.0 && tree.weight[child] * perWeight >= tree.capacity[child]) {
                    tree.flow[child] = tree.capacity[child];
                    taken += tree.capacity[child];
                    anyCapped = true;
                }
            }
            if (!anyCapped) {
                for (int child = start; child < end; child++) {
                    if (tree.flow[child] < 0.0) {
                        tree.flow[child] = tree.weight[child] * perWeight;
                    }
                }
                return;
            }
            remaining -= taken;
        }
        for (int child = start; child < end; child++) {
            if (tree.flow[child] < 0.0) {
                tree.flow[child] = 0.0;
            }
        }
    }

    private void transport(PumpNode pump) {
        FlowTree upstream = pump.upstream;
        for (int slot = upstream.size - 1; slot >= 0; slot--) {
            double planned = upstream.flow[slot];
            if (planned <= 0.0) {
                continue;
            }
            Node node = nodes[upstream.order[slot]];
            Parcel outgoing;
            if (node.isTerminal()) {
                node.extract(planned, transfer);
                node.countThroughput(transfer.volume());
                outgoing = transfer;
            } else if (node instanceof UnitPortNode port) {
                if (isUnitEntry(port, upstream.cameFrom[slot], true)) {
                    node.countThroughput(node.inbox.volume());
                    port.unit().accept(port.role(), node.inbox);
                    node.inbox.clear();
                    continue;
                }
                port.unit().release(port.role(), planned, transfer);
                node.countThroughput(transfer.volume());
                outgoing = transfer;
            } else {
                node.countThroughput(node.inbox.volume());
                node.transit(node.inbox);
                outgoing = node.inbox;
            }
            Parcel destination = slot == 0 ? pump.carried : nodes[upstream.order[upstream.parent[slot]]].inbox;
            destination.add(outgoing);
            outgoing.clear();
        }

        double moved = pump.carried.volume();
        pump.setMovedThisStep(moved);
        pump.countThroughput(moved);

        FlowTree downstream = pump.downstream;
        if (downstream.size == 0) {
            return;
        }
        nodes[downstream.order[0]].inbox.add(pump.carried);
        pump.carried.clear();
        for (int slot = 0; slot < downstream.size; slot++) {
            Node node = nodes[downstream.order[slot]];
            Parcel incoming = node.inbox;
            if (node instanceof UnitPortNode port) {
                if (isUnitEntry(port, downstream.cameFrom[slot], false)) {
                    node.countThroughput(incoming.volume());
                    port.unit().accept(port.role(), incoming);
                    incoming.clear();
                    continue;
                }
                port.unit().release(port.role(), downstream.flow[slot], incoming);
                node.countThroughput(incoming.volume());
            } else {
                if (incoming.isEmpty()) {
                    continue;
                }
                node.countThroughput(incoming.volume());
                if (node.isTerminal()) {
                    node.insert(incoming);
                    incoming.clear();
                    continue;
                }
                node.transit(incoming);
            }
            if (incoming.isEmpty()) {
                continue;
            }
            int start = downstream.childStart[slot];
            int end = start + downstream.childCount[slot];
            double plannedTotal = 0.0;
            for (int child = start; child < end; child++) {
                plannedTotal += downstream.flow[child];
            }
            if (plannedTotal > 0.0) {
                for (int child = start; child < end; child++) {
                    double share = incoming.volume() * downstream.flow[child] / plannedTotal;
                    nodes[downstream.order[child]].inbox.add(share, incoming.composition());
                }
                incoming.clear();
            }
        }
    }
}
