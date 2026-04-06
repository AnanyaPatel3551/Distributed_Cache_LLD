package com.cache;

public class Main{

public static void main(String[] args) {

    DistributedCache cache = new DistributedCache(2, 2);

    cache.put("A", 1);
    cache.put("B", 2);

    cache.get("A");

    cache.put("C", 3); // eviction happens

    cache.get("B"); // might be evicted
    cache.get("C");
    cache.get("D"); // DB fetch
}
}

