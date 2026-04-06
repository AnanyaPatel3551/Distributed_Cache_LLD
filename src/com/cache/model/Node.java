package com.cache.model;

public class Node {
    public String key;
    public int value;
    public Node prev;
    public Node next;


    public Node (String key , int value){
        this.key = key;
        this.value = value;
    }
}

// This represent one entry in cache.
//(key- remove from map , value - actual data , preve & next - for the Dll movement).