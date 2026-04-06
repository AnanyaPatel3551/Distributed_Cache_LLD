package com.cache.node;

import com.cache.eviction.EvictionPolicy;
import com.cache.eviction.LRUCache;

public class CacheNode {
    private EvictionPolicy cache;

    public CacheNode(int capacity) {
        this.cache = new LRUCache(capacity);
    }

    public Integer get(String key) {
        return cache.get(key);
    }

    public void put(String key, int value) {
        cache.put(key, value);
    }
}
