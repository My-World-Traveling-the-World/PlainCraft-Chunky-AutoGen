/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.AbstractMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

public final class SynchronizedCacheMapView<K, V>
extends AbstractMap<K, V> {
    private static final IdentityHashMap<Map<?, ?>, Map<?, ?>> CACHED_VIEWS = new IdentityHashMap();
    private final Map<K, V> delegate;
    private final Object lock;

    private SynchronizedCacheMapView(Map<K, V> map, Object object) {
        this.delegate = map;
        this.lock = object;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static <K, V> Map<K, V> wrap(Map<K, V> map, Object identityHashMap) {
        if (map == null || identityHashMap == null) {
            return map;
        }
        IdentityHashMap<Map<?, ?>, Map<?, ?>> identityHashMap2 = identityHashMap;
        synchronized (identityHashMap2) {
            if (map.isEmpty()) {
                return new SynchronizedCacheMapView<K, V>(map, identityHashMap);
            }
        }
        identityHashMap2 = CACHED_VIEWS;
        synchronized (identityHashMap2) {
            Map<?, ?> map2 = CACHED_VIEWS.get(map);
            if (map2 == null) {
                map2 = new SynchronizedCacheMapView(map, identityHashMap);
                CACHED_VIEWS.put(map, map2);
            }
            return map2;
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public V get(Object object) {
        Object object2 = this.lock;
        synchronized (object2) {
            return this.delegate.get(object);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public V put(K k, V v) {
        Object object = this.lock;
        synchronized (object) {
            return this.delegate.put(k, v);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public V remove(Object object) {
        Object object2 = this.lock;
        synchronized (object2) {
            return this.delegate.remove(object);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public boolean containsKey(Object object) {
        Object object2 = this.lock;
        synchronized (object2) {
            return this.delegate.containsKey(object);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public int size() {
        Object object = this.lock;
        synchronized (object) {
            return this.delegate.size();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public void clear() {
        Object object = this.lock;
        synchronized (object) {
            this.delegate.clear();
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public V computeIfAbsent(K k, Function<? super K, ? extends V> function) {
        Object object = this.lock;
        synchronized (object) {
            return this.delegate.computeIfAbsent((K)k, function);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    @Override
    public Set<Map.Entry<K, V>> entrySet() {
        Object object = this.lock;
        synchronized (object) {
            return new LinkedHashMap<K, V>(this.delegate).entrySet();
        }
    }
}

