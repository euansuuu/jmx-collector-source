// 
// Decompiled by Procyon v0.6.0
// 

package org.apache.hadoop.net;

import org.apache.commons.logging.LogFactory;
import com.google.common.base.Preconditions;
import java.util.Collections;
import com.google.common.collect.Lists;
import java.util.TreeMap;
import java.util.Iterator;
import com.google.common.annotations.VisibleForTesting;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import org.apache.hadoop.util.ReflectionUtils;
import org.apache.hadoop.conf.Configuration;
import java.util.Random;
import java.util.concurrent.locks.ReadWriteLock;
import org.apache.commons.logging.Log;
import org.apache.hadoop.classification.InterfaceStability;
import org.apache.hadoop.classification.InterfaceAudience;

@InterfaceAudience.LimitedPrivate({ "HDFS", "MapReduce" })
@InterfaceStability.Unstable
public class NetworkTopology
{
    public static final String DEFAULT_RACK = "/default-rack";
    public static final int DEFAULT_HOST_LEVEL = 2;
    public static final Log LOG;
    InnerNode clusterMap;
    private int depthOfAllLeaves;
    protected int numOfRacks;
    private boolean clusterEverBeenMultiRack;
    protected ReadWriteLock netlock;
    private static final Random r;
    
    public static NetworkTopology getInstance(final Configuration conf) {
        return ReflectionUtils.newInstance(conf.getClass("net.topology.impl", NetworkTopology.class, NetworkTopology.class), conf);
    }
    
    public NetworkTopology() {
        this.depthOfAllLeaves = -1;
        this.numOfRacks = 0;
        this.clusterEverBeenMultiRack = false;
        this.netlock = new ReentrantReadWriteLock();
        this.clusterMap = new InnerNode("");
    }
    
    public void add(final Node node) {
        if (node == null) {
            return;
        }
        final int newDepth = NodeBase.locationToDepth(node.getNetworkLocation()) + 1;
        this.netlock.writeLock().lock();
        try {
            final String oldTopoStr = this.toString();
            if (node instanceof InnerNode) {
                throw new IllegalArgumentException("Not allow to add an inner node: " + NodeBase.getPath(node));
            }
            if (this.depthOfAllLeaves != -1 && this.depthOfAllLeaves != newDepth) {
                NetworkTopology.LOG.error("Error: can't add leaf node " + NodeBase.getPath(node) + " at depth " + newDepth + " to topology:\n" + oldTopoStr);
                throw new InvalidTopologyException("Failed to add " + NodeBase.getPath(node) + ": You cannot have a rack and a non-rack node at the same " + "level of the network topology.");
            }
            final Node rack = this.getNodeForNetworkLocation(node);
            if (rack != null && !(rack instanceof InnerNode)) {
                throw new IllegalArgumentException("Unexpected data node " + node.toString() + " at an illegal network location");
            }
            if (this.clusterMap.add(node)) {
                NetworkTopology.LOG.info("Adding a new node: " + NodeBase.getPath(node));
                if (rack == null) {
                    this.incrementRacks();
                }
                if (!(node instanceof InnerNode) && this.depthOfAllLeaves == -1) {
                    this.depthOfAllLeaves = node.getLevel();
                }
            }
            if (NetworkTopology.LOG.isDebugEnabled()) {
                NetworkTopology.LOG.debug("NetworkTopology became:\n" + this.toString());
            }
        }
        finally {
            this.netlock.writeLock().unlock();
        }
    }
    
    protected void incrementRacks() {
        ++this.numOfRacks;
        if (!this.clusterEverBeenMultiRack && this.numOfRacks > 1) {
            this.clusterEverBeenMultiRack = true;
        }
    }
    
    protected Node getNodeForNetworkLocation(final Node node) {
        return this.getNode(node.getNetworkLocation());
    }
    
    public List<Node> getDatanodesInRack(String loc) {
        this.netlock.readLock().lock();
        try {
            loc = NodeBase.normalize(loc);
            if (!"".equals(loc)) {
                loc = loc.substring(1);
            }
            final InnerNode rack = (InnerNode)this.clusterMap.getLoc(loc);
            if (rack == null) {
                return null;
            }
            return new ArrayList<Node>(rack.getChildren());
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    public void remove(final Node node) {
        if (node == null) {
            return;
        }
        if (node instanceof InnerNode) {
            throw new IllegalArgumentException("Not allow to remove an inner node: " + NodeBase.getPath(node));
        }
        NetworkTopology.LOG.info("Removing a node: " + NodeBase.getPath(node));
        this.netlock.writeLock().lock();
        try {
            if (this.clusterMap.remove(node)) {
                final InnerNode rack = (InnerNode)this.getNode(node.getNetworkLocation());
                if (rack == null) {
                    --this.numOfRacks;
                }
            }
            if (NetworkTopology.LOG.isDebugEnabled()) {
                NetworkTopology.LOG.debug("NetworkTopology became:\n" + this.toString());
            }
        }
        finally {
            this.netlock.writeLock().unlock();
        }
    }
    
    public boolean contains(final Node node) {
        if (node == null) {
            return false;
        }
        this.netlock.readLock().lock();
        try {
            Node parent = node.getParent();
            for (int level = node.getLevel(); parent != null && level > 0; parent = parent.getParent(), --level) {
                if (parent == this.clusterMap) {
                    return true;
                }
            }
        }
        finally {
            this.netlock.readLock().unlock();
        }
        return false;
    }
    
    public Node getNode(String loc) {
        this.netlock.readLock().lock();
        try {
            loc = NodeBase.normalize(loc);
            if (!"".equals(loc)) {
                loc = loc.substring(1);
            }
            return this.clusterMap.getLoc(loc);
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    public boolean hasClusterEverBeenMultiRack() {
        return this.clusterEverBeenMultiRack;
    }
    
    public String getRack(final String loc) {
        return loc;
    }
    
    public int getNumOfRacks() {
        this.netlock.readLock().lock();
        try {
            return this.numOfRacks;
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    public int getNumOfLeaves() {
        this.netlock.readLock().lock();
        try {
            return this.clusterMap.getNumOfLeaves();
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    public int getDistance(final Node node1, final Node node2) {
        if (node1 == node2) {
            return 0;
        }
        Node n1 = node1;
        Node n2 = node2;
        int dis = 0;
        this.netlock.readLock().lock();
        try {
            int level1;
            int level2;
            for (level1 = node1.getLevel(), level2 = node2.getLevel(); n1 != null && level1 > level2; n1 = n1.getParent(), --level1, ++dis) {}
            while (n2 != null && level2 > level1) {
                n2 = n2.getParent();
                --level2;
                ++dis;
            }
            while (n1 != null && n2 != null && n1.getParent() != n2.getParent()) {
                n1 = n1.getParent();
                n2 = n2.getParent();
                dis += 2;
            }
        }
        finally {
            this.netlock.readLock().unlock();
        }
        if (n1 == null) {
            NetworkTopology.LOG.warn("The cluster does not contain node: " + NodeBase.getPath(node1));
            return Integer.MAX_VALUE;
        }
        if (n2 == null) {
            NetworkTopology.LOG.warn("The cluster does not contain node: " + NodeBase.getPath(node2));
            return Integer.MAX_VALUE;
        }
        return dis + 2;
    }
    
    public boolean isOnSameRack(final Node node1, final Node node2) {
        if (node1 == null || node2 == null) {
            return false;
        }
        this.netlock.readLock().lock();
        try {
            return this.isSameParents(node1, node2);
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    public boolean isNodeGroupAware() {
        return false;
    }
    
    public boolean isOnSameNodeGroup(final Node node1, final Node node2) {
        return false;
    }
    
    protected boolean isSameParents(final Node node1, final Node node2) {
        return node1.getParent() == node2.getParent();
    }
    
    @VisibleForTesting
    void setRandomSeed(final long seed) {
        NetworkTopology.r.setSeed(seed);
    }
    
    public Node chooseRandom(final String scope) {
        this.netlock.readLock().lock();
        try {
            if (scope.startsWith("~")) {
                return this.chooseRandom("", scope.substring(1));
            }
            return this.chooseRandom(scope, null);
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    private Node chooseRandom(final String scope, String excludedScope) {
        if (excludedScope != null) {
            if (scope.startsWith(excludedScope)) {
                return null;
            }
            if (!excludedScope.startsWith(scope)) {
                excludedScope = null;
            }
        }
        Node node = this.getNode(scope);
        if (!(node instanceof InnerNode)) {
            return node;
        }
        final InnerNode innerNode = (InnerNode)node;
        int numOfDatanodes = innerNode.getNumOfLeaves();
        if (excludedScope == null) {
            node = null;
        }
        else {
            node = this.getNode(excludedScope);
            if (!(node instanceof InnerNode)) {
                --numOfDatanodes;
            }
            else {
                numOfDatanodes -= ((InnerNode)node).getNumOfLeaves();
            }
        }
        if (numOfDatanodes == 0) {
            throw new InvalidTopologyException("Failed to find datanode (scope=\"" + String.valueOf(scope) + "\" excludedScope=\"" + String.valueOf(excludedScope) + "\").");
        }
        final int leaveIndex = NetworkTopology.r.nextInt(numOfDatanodes);
        return innerNode.getLeaf(leaveIndex, node);
    }
    
    public List<Node> getLeaves(final String scope) {
        final Node node = this.getNode(scope);
        final List<Node> leafNodes = new ArrayList<Node>();
        if (!(node instanceof InnerNode)) {
            leafNodes.add(node);
        }
        else {
            final InnerNode innerNode = (InnerNode)node;
            for (int i = 0; i < innerNode.getNumOfLeaves(); ++i) {
                leafNodes.add(innerNode.getLeaf(i, null));
            }
        }
        return leafNodes;
    }
    
    public int countNumOfAvailableNodes(String scope, final Collection<Node> excludedNodes) {
        boolean isExcluded = false;
        if (scope.startsWith("~")) {
            isExcluded = true;
            scope = scope.substring(1);
        }
        scope = NodeBase.normalize(scope);
        int excludedCountInScope = 0;
        int excludedCountOffScope = 0;
        this.netlock.readLock().lock();
        try {
            for (Node node : excludedNodes) {
                node = this.getNode(NodeBase.getPath(node));
                if (node == null) {
                    continue;
                }
                if ((NodeBase.getPath(node) + "/").startsWith(scope + "/")) {
                    ++excludedCountInScope;
                }
                else {
                    ++excludedCountOffScope;
                }
            }
            final Node n = this.getNode(scope);
            int scopeNodeCount = 0;
            if (n != null) {
                ++scopeNodeCount;
            }
            if (n instanceof InnerNode) {
                scopeNodeCount = ((InnerNode)n).getNumOfLeaves();
            }
            if (isExcluded) {
                return this.clusterMap.getNumOfLeaves() - scopeNodeCount - excludedCountOffScope;
            }
            return scopeNodeCount - excludedCountInScope;
        }
        finally {
            this.netlock.readLock().unlock();
        }
    }
    
    @Override
    public String toString() {
        final StringBuilder tree = new StringBuilder();
        tree.append("Number of racks: ");
        tree.append(this.numOfRacks);
        tree.append("\n");
        final int numOfLeaves = this.getNumOfLeaves();
        tree.append("Expected number of leaves:");
        tree.append(numOfLeaves);
        tree.append("\n");
        for (int i = 0; i < numOfLeaves; ++i) {
            tree.append(NodeBase.getPath(this.clusterMap.getLeaf(i, null)));
            tree.append("\n");
        }
        return tree.toString();
    }
    
    public static String getFirstHalf(final String networkLocation) {
        final int index = networkLocation.lastIndexOf("/");
        return networkLocation.substring(0, index);
    }
    
    public static String getLastHalf(final String networkLocation) {
        final int index = networkLocation.lastIndexOf("/");
        return networkLocation.substring(index);
    }
    
    protected int getWeight(final Node reader, final Node node) {
        int weight = 2;
        if (reader != null) {
            if (reader.equals(node)) {
                weight = 0;
            }
            else if (this.isOnSameRack(reader, node)) {
                weight = 1;
            }
        }
        return weight;
    }
    
    public void sortByDistance(final Node reader, final Node[] nodes, final int activeLen) {
        final int[] weights = new int[activeLen];
        for (int i = 0; i < activeLen; ++i) {
            weights[i] = this.getWeight(reader, nodes[i]);
        }
        final TreeMap<Integer, List<Node>> tree = new TreeMap<Integer, List<Node>>();
        for (int j = 0; j < activeLen; ++j) {
            final int weight = weights[j];
            final Node node = nodes[j];
            List<Node> list = tree.get(weight);
            if (list == null) {
                list = (List<Node>)Lists.newArrayListWithExpectedSize(1);
                tree.put(weight, list);
            }
            list.add(node);
        }
        int idx = 0;
        for (final List<Node> list2 : tree.values()) {
            if (list2 != null) {
                Collections.shuffle(list2, NetworkTopology.r);
                for (final Node n : list2) {
                    nodes[idx] = n;
                    ++idx;
                }
            }
        }
        Preconditions.checkState(idx == activeLen, (Object)"Sorted the wrong number of nodes!");
    }
    
    static {
        LOG = LogFactory.getLog(NetworkTopology.class);
        r = new Random();
    }
    
    public static class InvalidTopologyException extends RuntimeException
    {
        private static final long serialVersionUID = 1L;
        
        public InvalidTopologyException(final String msg) {
            super(msg);
        }
    }
    
    static class InnerNode extends NodeBase
    {
        protected List<Node> children;
        private int numOfLeaves;
        
        InnerNode(final String path) {
            super(path);
            this.children = new ArrayList<Node>();
        }
        
        InnerNode(final String name, final String location) {
            super(name, location);
            this.children = new ArrayList<Node>();
        }
        
        InnerNode(final String name, final String location, final InnerNode parent, final int level) {
            super(name, location, parent, level);
            this.children = new ArrayList<Node>();
        }
        
        List<Node> getChildren() {
            return this.children;
        }
        
        int getNumOfChildren() {
            return this.children.size();
        }
        
        boolean isRack() {
            if (this.children.isEmpty()) {
                return true;
            }
            final Node firstChild = this.children.get(0);
            return !(firstChild instanceof InnerNode);
        }
        
        boolean isAncestor(final Node n) {
            return NodeBase.getPath(this).equals("/") || (n.getNetworkLocation() + "/").startsWith(NodeBase.getPath(this) + "/");
        }
        
        boolean isParent(final Node n) {
            return n.getNetworkLocation().equals(NodeBase.getPath(this));
        }
        
        private String getNextAncestorName(final Node n) {
            if (!this.isAncestor(n)) {
                throw new IllegalArgumentException(this + "is not an ancestor of " + n);
            }
            String name = n.getNetworkLocation().substring(NodeBase.getPath(this).length());
            if (name.charAt(0) == '/') {
                name = name.substring(1);
            }
            final int index = name.indexOf(47);
            if (index != -1) {
                name = name.substring(0, index);
            }
            return name;
        }
        
        boolean add(final Node n) {
            if (!this.isAncestor(n)) {
                throw new IllegalArgumentException(n.getName() + ", which is located at " + n.getNetworkLocation() + ", is not a decendent of " + NodeBase.getPath(this));
            }
            if (this.isParent(n)) {
                n.setParent(this);
                n.setLevel(this.level + 1);
                for (int i = 0; i < this.children.size(); ++i) {
                    if (this.children.get(i).getName().equals(n.getName())) {
                        this.children.set(i, n);
                        return false;
                    }
                }
                this.children.add(n);
                ++this.numOfLeaves;
                return true;
            }
            final String parentName = this.getNextAncestorName(n);
            InnerNode parentNode = null;
            for (int j = 0; j < this.children.size(); ++j) {
                if (this.children.get(j).getName().equals(parentName)) {
                    parentNode = this.children.get(j);
                    break;
                }
            }
            if (parentNode == null) {
                parentNode = this.createParentNode(parentName);
                this.children.add(parentNode);
            }
            if (parentNode.add(n)) {
                ++this.numOfLeaves;
                return true;
            }
            return false;
        }
        
        protected InnerNode createParentNode(final String parentName) {
            return new InnerNode(parentName, NodeBase.getPath(this), this, this.getLevel() + 1);
        }
        
        boolean remove(final Node n) {
            final String parent = n.getNetworkLocation();
            final String currentPath = NodeBase.getPath(this);
            if (!this.isAncestor(n)) {
                throw new IllegalArgumentException(n.getName() + ", which is located at " + parent + ", is not a descendent of " + currentPath);
            }
            if (this.isParent(n)) {
                for (int i = 0; i < this.children.size(); ++i) {
                    if (this.children.get(i).getName().equals(n.getName())) {
                        this.children.remove(i);
                        --this.numOfLeaves;
                        n.setParent(null);
                        return true;
                    }
                }
                return false;
            }
            final String parentName = this.getNextAncestorName(n);
            InnerNode parentNode = null;
            int j;
            for (j = 0; j < this.children.size(); ++j) {
                if (this.children.get(j).getName().equals(parentName)) {
                    parentNode = this.children.get(j);
                    break;
                }
            }
            if (parentNode == null) {
                return false;
            }
            final boolean isRemoved = parentNode.remove(n);
            if (isRemoved) {
                if (parentNode.getNumOfChildren() == 0) {
                    this.children.remove(j);
                }
                --this.numOfLeaves;
            }
            return isRemoved;
        }
        
        private Node getLoc(final String loc) {
            if (loc == null || loc.length() == 0) {
                return this;
            }
            final String[] path = loc.split("/", 2);
            Node childnode = null;
            for (int i = 0; i < this.children.size(); ++i) {
                if (this.children.get(i).getName().equals(path[0])) {
                    childnode = this.children.get(i);
                }
            }
            if (childnode == null) {
                return null;
            }
            if (path.length == 1) {
                return childnode;
            }
            if (childnode instanceof InnerNode) {
                return ((InnerNode)childnode).getLoc(path[1]);
            }
            return null;
        }
        
        Node getLeaf(int leafIndex, Node excludedNode) {
            int count = 0;
            final boolean isLeaf = excludedNode == null || !(excludedNode instanceof InnerNode);
            final int numOfExcludedLeaves = isLeaf ? 1 : ((InnerNode)excludedNode).getNumOfLeaves();
            if (!this.isLeafParent()) {
                for (int i = 0; i < this.children.size(); ++i) {
                    final InnerNode child = this.children.get(i);
                    if (excludedNode == null || excludedNode != child) {
                        int numOfLeaves = child.getNumOfLeaves();
                        if (excludedNode != null && child.isAncestor(excludedNode)) {
                            numOfLeaves -= numOfExcludedLeaves;
                        }
                        if (count + numOfLeaves > leafIndex) {
                            return child.getLeaf(leafIndex - count, excludedNode);
                        }
                        count += numOfLeaves;
                    }
                    else {
                        excludedNode = null;
                    }
                }
                return null;
            }
            if (isLeaf) {
                final int excludedIndex = this.children.indexOf(excludedNode);
                if (excludedIndex != -1 && leafIndex >= 0) {
                    leafIndex = ((leafIndex >= excludedIndex) ? (leafIndex + 1) : leafIndex);
                }
            }
            if (leafIndex < 0 || leafIndex >= this.getNumOfChildren()) {
                return null;
            }
            return this.children.get(leafIndex);
        }
        
        protected boolean isLeafParent() {
            return this.isRack();
        }
        
        protected boolean areChildrenLeaves() {
            return this.isRack();
        }
        
        int getNumOfLeaves() {
            return this.numOfLeaves;
        }
    }
}
