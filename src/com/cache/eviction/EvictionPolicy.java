package com.cache.eviction;

public interface EvictionPolicy {

    Integer get(String key);
    void put (String key , int value);
}

// here , we are having this as an interface because so that we can have different eviction policy that we want in the future
// like : LRU , MRU , LFU  , MFU
// and we don't need to change the CacheNode.
