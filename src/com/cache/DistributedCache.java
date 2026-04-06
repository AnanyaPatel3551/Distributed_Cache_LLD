package com.cache;

import java.util.*;

import com.cache.db.Database;
import com.cache.node.CacheNode;
import com.cache.strategy.DistributionStrategy;
import com.cache.strategy.ModuloStrategy;

import java.util.List;

public class DistributedCache {
    private List<CacheNode> nodes;
    private DistributionStrategy strategy;
    private Database db;

    public DistributedCache(int numNodes, int capacityPerNode) {
        this.nodes = new ArrayList<>();
        this.strategy = new ModuloStrategy();
        this.db = new Database();

        for (int i = 0; i < numNodes; i++) {
            nodes.add(new CacheNode(capacityPerNode));
        }
    }

    public int get(String key) {
        int index = strategy.getNodeIndex(key, nodes.size());
        CacheNode node = nodes.get(index);

        Integer value = node.get(key);

        if (value != null) {
            System.out.println("Cache HIT at node " + index);
            return value;
        }

        System.out.println("Cache MISS at node " + index);

        int dbValue = db.get(key);
        node.put(key, dbValue);

        return dbValue;
    }

    public void put(String key, int value) {
        int index = strategy.getNodeIndex(key, nodes.size());
        CacheNode node = nodes.get(index);

        node.put(key, value);
    }
}
