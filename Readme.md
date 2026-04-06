# Distributed Cache System

> *Fast access · Scalable design · Clean extensibility*

A production-grade **Low-Level Design (LLD)** implementation of a distributed cache system in Java. Distributes data across configurable cache nodes using pluggable distribution strategies and eviction policies.



## Overview

This project simulates how real-world distributed caching systems (like **Redis Cluster** or **Memcached**) operate at the design level — without real network communication. The entire system is in-memory and focuses on clean OOP, interface segregation, and strategy injection.

---

## Features

| Feature | Status | Notes |
|---|---|---|
| `get(key)` | ✅ | Cache-hit returns instantly; miss fetches from DB |
| `put(key, value)` | ✅ | Routes to node; evicts if at capacity |
| LRU Eviction | ✅ | HashMap + Doubly Linked List, O(1) |
| Modulo Distribution | ✅ | `hash(key) % numberOfNodes` |
| Pluggable strategy | ✅ | Swap in Consistent Hashing with zero changes to core |
| Pluggable eviction | ✅ | Swap in LFU or MRU without touching CacheNode |
| Configurable node count | ✅ | Pass `n` at construction time |

---

## Architecture

```
Client
   │
   ▼
DistributedCache          ← entry point; owns the node list + strategy
   │           │
   ▼           ▼
DistributionStrategy    Database
   │                     (fallback on cache miss)
   ▼
CacheNode  ×  N           ← one per shard
   │
   ▼
EvictionPolicy            ← interface
   │
   ▼
LRUCache                  ← HashMap + Doubly Linked List
```

---

## Class Diagram

```
┌──────────────────────────────────────────────────────────────────────┐
│                        DistributedCache                              │
│  - nodes: List<CacheNode>                                            │
│  - strategy: DistributionStrategy                                    │
│  - database: Database                                                │
│  + get(key): Object                                                  │
│  + put(key, value): void                                             │
└──────────────────┬──────────────────────┬───────────────────────────┘
                   │ uses                 │ manages
                   ▼                      ▼
   ┌───────────────────────┐   ┌──────────────────────┐
   │  «interface»          │   │      CacheNode        │
   │  DistributionStrategy │   │  - nodeId: int        │
   │  + getNodeIndex(...)  │   │  - policy: Eviction   │
   └─────────┬─────────────┘   │  + get(key)           │
             │                 │  + put(key, value)    │
    ┌────────┴──────────┐      └──────────┬────────────┘
    │                   │                 │ delegates
    ▼                   ▼                 ▼
ModuloStrategy   ConsistentHashing  «interface»
(current)        (future)           EvictionPolicy
                                    + get(key)
                                    + put(key, value)
                                          │
                               ┌──────────┴──────────┐
                               │                     │
                               ▼                     ▼
                           LRUCache              LFUCache
                         - capacity                (future)
                         - map: HashMap
                         - head, tail: Node
                         + get / put
                               │ composed of
                               ▼
                             Node
                           key, value
                           prev, next
```

**PlantUML source** (paste into IntelliJ PlantUML plugin):

```plantuml
@startuml
interface DistributionStrategy {
  +getNodeIndex(key, totalNodes): int
}
class ModuloStrategy implements DistributionStrategy {
  +getNodeIndex(key, totalNodes): int
}
class ConsistentHashing implements DistributionStrategy {
  +getNodeIndex(key, totalNodes): int
}

class DistributedCache {
  -nodes: List<CacheNode>
  -strategy: DistributionStrategy
  -database: Database
  +get(key): Object
  +put(key, value): void
}

interface EvictionPolicy {
  +get(key): Object
  +put(key, value): void
}
class LRUCache implements EvictionPolicy {
  -capacity: int
  -map: HashMap<String, Node>
  -head: Node
  -tail: Node
  +get(key): Object
  +put(key, value): void
  -moveToFront(node): void
  -evict(): void
}
class LFUCache implements EvictionPolicy {
  +get(key): Object
  +put(key, value): void
}
class Node {
  +key: String
  +value: Object
  +prev: Node
  +next: Node
}
class CacheNode {
  -nodeId: int
  -evictionPolicy: EvictionPolicy
  +get(key): Object
  +put(key, value): void
}
class Database {
  +get(key): Object
  +put(key, value): void
}

DistributedCache --> DistributionStrategy : uses
DistributedCache --> CacheNode : manages
DistributedCache --> Database : fallback
CacheNode --> EvictionPolicy : delegates to
LRUCache --> Node : composed of
@enduml
```

---

## Flow Diagrams

### GET Operation

```
Client ──get(key)──► DistributedCache
                          │
                          ▼
                   DistributionStrategy
                   getNodeIndex(key, n)
                          │
                          ▼
                      CacheNode
                          │
                    ┌─────▼──────┐
                    │ Cache hit? │
                    └─────┬──────┘
                   YES    │    NO
                   ◄──────┘    │
                Return val     ▼
                           Database.get(key)
                               │
                               ▼
                         CacheNode.put(key, val)
                         LRU updated
                               │
                               ▼
                         Return val to Client
```

### PUT Operation

```
Client ──put(key, val)──► DistributedCache
                               │
                               ▼
                       DistributionStrategy
                       hash(key) % nodes
                               │
                               ▼
                           CacheNode
                               │
                         ┌─────▼──────────┐
                         │ At capacity?   │
                         └─────┬──────────┘
                        NO     │     YES
                        │      │─────► evict LRU node
                        │      │            │
                        ▼      ▼            ▼
                    LRUCache.put()     HashMap remove
                    Move to MRU        DLL tail remove
                    HashMap insert
                               │
                               ▼
                         Database.put() (async / assumed)
```

---

## Component Reference

### `DistributedCache`

The entry point. Holds a list of `CacheNode` instances and a `DistributionStrategy`. All `get`/`put` calls flow through here. On a cache miss, it calls the `Database`, stores the result back into the node, and returns the value.

### `DistributionStrategy` (interface)

```java
public interface DistributionStrategy {
    int getNodeIndex(String key, int totalNodes);
}
```

Implemented by `ModuloStrategy`:

```java
return Math.abs(key.hashCode()) % totalNodes;
```

### `CacheNode`

Represents a single cache shard. Delegates all storage decisions to an injected `EvictionPolicy`. Has no direct knowledge of how data is stored — purely a coordinator.

### `EvictionPolicy` (interface)

```java
public interface EvictionPolicy {
    Object get(String key);
    void put(String key, Object value);
}
```

### `LRUCache`

Core implementation. Uses two data structures in tandem:

- **HashMap** `key → DLL Node` for O(1) lookup
- **Doubly Linked List** to track recency; head = most recently used, tail = least recently used

On `get`: if key exists, move its node to the front of the DLL.  
On `put`: if at capacity, remove the tail node (LRU) before inserting new node at head.

### `Database`

A mock class simulating a backing store. Called only on cache miss.

---

## Design Patterns

| Pattern | Where used |
|---|---|
| Strategy | `DistributionStrategy` — swap distribution without changing core logic |
| Strategy | `EvictionPolicy` — swap LRU/LFU/MRU without changing `CacheNode` |
| Dependency Injection | `DistributedCache` receives strategy; `CacheNode` receives policy |
| Facade | `DistributedCache` hides all node-routing complexity from the client |

---

## Dry Run Example

**Setup:** 2 nodes, capacity = 2 per node

```
put("A", 1)  → hash("A") % 2 = 1  → Node1: [A=1]
put("B", 2)  → hash("B") % 2 = 0  → Node0: [B=2]
put("C", 3)  → hash("C") % 2 = 1  → Node1: [A=1, C=3]  (capacity reached)
get("A")     → Node1 HIT → move A to MRU → [C=3, A=1] in LRU order
put("D", 4)  → Node1 full → evict LRU = C → Node1: [A=1, D=4]
```

---

## Time Complexity

| Operation | Time |
|---|---|
| `get(key)` — cache hit | O(1) |
| `get(key)` — cache miss | O(1) cache + O(DB) |
| `put(key, value)` | O(1) |
| LRU eviction | O(1) |
| Node lookup via strategy | O(1) |

---

## Extensibility

### Adding Consistent Hashing

```java
public class ConsistentHashingStrategy implements DistributionStrategy {
    @Override
    public int getNodeIndex(String key, int totalNodes) {
        // virtual nodes + sorted ring lookup
    }
}
// Inject at construction — zero changes elsewhere
DistributedCache cache = new DistributedCache(nodes, new ConsistentHashingStrategy(), db);
```

### Adding LFU Eviction

```java
public class LFUCache implements EvictionPolicy {
    @Override
    public Object get(String key) { /* update frequency */ }
    @Override
    public void put(String key, Object value) { /* evict min-frequency */ }
}
// Inject per node — zero changes to CacheNode or DistributedCache
CacheNode node = new CacheNode(id, new LFUCache(capacity));
```

---

## Getting Started in IntelliJ IDEA

### Prerequisites

- IntelliJ IDEA (Community or Ultimate — both work)
- JDK 11 or later

### Step-by-step setup

**1. Open the project**

```
File → Open → select the project root folder
```

IntelliJ auto-detects `pom.xml` (Maven) or `build.gradle` (Gradle) and imports dependencies.

**2. Set the JDK**

```
File → Project Structure (Ctrl+Alt+Shift+S)
  → Project
  → SDK → select JDK 11+
  → Language level → 11
→ Apply → OK
```

**3. Create the package structure**

In the Project panel, right-click `src/main/java` → New → Package, and create:

```
com.distributedcache
com.distributedcache.strategy
com.distributedcache.eviction
com.distributedcache.node
com.distributedcache.db
```

**4. Create each class**

Right-click the target package → New → Java Class, then select Interface or Class:

| File | Package | Type |
|---|---|---|
| `DistributedCache` | `com.distributedcache` | Class |
| `Main` | `com.distributedcache` | Class |
| `DistributionStrategy` | `com.distributedcache.strategy` | Interface |
| `ModuloStrategy` | `com.distributedcache.strategy` | Class |
| `CacheNode` | `com.distributedcache.node` | Class |
| `EvictionPolicy` | `com.distributedcache.eviction` | Interface |
| `LRUCache` | `com.distributedcache.eviction` | Class |
| `Node` | `com.distributedcache.eviction` | Class |
| `Database` | `com.distributedcache.db` | Class |

**5. Run the project**

Open `Main.java` → click the green ▶ gutter icon next to `main()`.

Or use the top toolbar:

```
Run → Run 'Main'
```

Or keyboard shortcut: `Shift + F10`

**6. Expected console output**

```
[MISS] key=user:1 → fetching from DB
[HIT]  key=user:1 → returned from cache (Node 1)
[PUT]  key=user:2 → stored in Node 0
[EVICT] Node 1 at capacity → evicted LRU entry
```

### Install the PlantUML plugin (for diagrams in IntelliJ)

```
File → Settings (Ctrl+Alt+S)
  → Plugins
  → Marketplace
  → search: "PlantUML Integration"
  → Install → Restart IDE
```

Create `diagram.puml` in the project root, paste the PlantUML source from the [Class Diagram](#class-diagram) section above, and click the preview panel on the right to render it.

---

## Project Structure

```
distributed-cache/
├── src/
│   └── main/
│       └── java/
│           └── com/distributedcache/
│               ├── Main.java
│               ├── DistributedCache.java
│               ├── strategy/
│               │   ├── DistributionStrategy.java   ← interface
│               │   ├── ModuloStrategy.java
│               │   └── ConsistentHashing.java      ← future
│               ├── eviction/
│               │   ├── EvictionPolicy.java         ← interface
│               │   ├── LRUCache.java
│               │   ├── LFUCache.java               ← future
│               │   └── Node.java
│               ├── node/
│               │   └── CacheNode.java
│               └── db/
│                   └── Database.java
├── diagram.puml
├── README.md
└── pom.xml
```

---

## Assumptions

- Keys are unique strings.
- The `Database` interface is already available; this project uses an in-memory mock.
- No real network communication between nodes — purely in-memory LLD exercise.
- Database writes on `put` are assumed to succeed (fire-and-forget or synchronous depending on your choice).
- Thread safety is not implemented in this version.

---

## Future Improvements

| Improvement | Notes |
|---|---|
| Thread safety | Add `ReentrantReadWriteLock` per `CacheNode` |
| Consistent hashing | Reduces remapping when nodes are added or removed |
| TTL support | Expire entries after a configurable duration |
| Node replication | Replicate each key to N nodes for fault tolerance |
| Metrics & monitoring | Track hit rate, eviction count, latency per node |
| Async DB writes | Use `CompletableFuture` for non-blocking persistence |
| LFU / MRU eviction | Plug in via `EvictionPolicy` — zero changes to core |

---

*Implemented as part of Low-Level Design practice — distributed systems, caching strategies, and clean OOP.*