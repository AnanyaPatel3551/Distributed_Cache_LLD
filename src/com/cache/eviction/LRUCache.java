package com.cache.eviction;

import com.cache.model.Node;

import java.util.*;

public class LRUCache implements EvictionPolicy {
    private int capacity;
    private Map<String, Node> map;
    private Node head;
    private Node tail;

    public LRUCache(int capacity) {
        this.capacity = capacity;
        this.map = new HashMap<>();

        head = new Node("HEAD", -1);
        tail = new Node("TAIL", -1);

        head.next = tail;
        tail.prev = head;

    }

    @Override
    public Integer get(String key) {
        return 0;
    }

    @Override
    public void put(String key, int value) {

    }
}
