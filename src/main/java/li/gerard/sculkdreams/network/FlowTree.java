package li.gerard.sculkdreams.network;

final class FlowTree {
    final int[] order;
    final int[] parent;
    final int[] cameFrom;
    final int[] childStart;
    final int[] childCount;
    final double[] capacity;
    final double[] weight;
    final double[] flow;
    int size;

    FlowTree(int nodeCount) {
        order = new int[nodeCount];
        parent = new int[nodeCount];
        cameFrom = new int[nodeCount];
        childStart = new int[nodeCount];
        childCount = new int[nodeCount];
        capacity = new double[nodeCount];
        weight = new double[nodeCount];
        flow = new double[nodeCount];
    }

    void append(int node, int fromNode, int parentSlot) {
        order[size] = node;
        cameFrom[size] = fromNode;
        parent[size] = parentSlot;
        flow[size] = 0.0;
        size++;
    }
}
