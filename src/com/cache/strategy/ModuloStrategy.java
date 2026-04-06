package com.cache.strategy;

public class ModuloStrategy implements DistributionStrategy{
    @Override
    public int getNodeIndex(String key, int totalNodes) {
        return Math.abs(key.hashCode()) % totalNodes;
    }
}
