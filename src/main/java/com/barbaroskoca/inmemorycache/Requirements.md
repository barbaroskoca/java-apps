# Requirements

## What will be the Main operations?

- put(K key,V value, long ttl);
 params will be generic, ttl will be long

- get(key)

- remove(key)

is ttl seconds? Yes

## What should happen when key expires?

get should return null, 
expired entry should removed

## What data structure should we use?
Map

## Do we need thread safety?
Yes, so ConcurrentHashMap as data structure.



