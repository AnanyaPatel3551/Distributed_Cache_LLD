package com.cache.db;

public class Database {

    public int get(String key) {
        System.out.println("Fetching from DB for key: " + key);
        return key.hashCode();
    }
}