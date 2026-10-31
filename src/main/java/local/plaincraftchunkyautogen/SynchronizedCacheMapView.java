package local.plaincraftchunkyautogen;

import java.util.AbstractMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Function;

public final class SynchronizedCacheMapView<K, V> extends AbstractMap<K, V> {
   private static final IdentityHashMap<Map<?, ?>, Map<?, ?>> CACHED_VIEWS = new IdentityHashMap<>();
   private final Map<K, V> delegate;
   private final Object lock;

   private SynchronizedCacheMapView(Map<K, V> var1, Object var2) {
      this.delegate = var1;
      this.lock = var2;
   }

   public static <K, V> Map<K, V> wrap(Map<K, V> var0, Object var1) {
      if (var0 != null && var1 != null) {
         synchronized (var1) {
            if (var0.isEmpty()) {
               return new SynchronizedCacheMapView<>(var0, var1);
            }
         }

         synchronized (CACHED_VIEWS) {
            Object var3 = CACHED_VIEWS.get(var0);
            if (var3 == null) {
               var3 = new SynchronizedCacheMapView(var0, var1);
               CACHED_VIEWS.put(var0, (Map<?, ?>)var3);
            }

            return (Map<K, V>)var3;
         }
      } else {
         return var0;
      }
   }

   @Override
   public V get(Object var1) {
      synchronized (this.lock) {
         return this.delegate.get(var1);
      }
   }

   @Override
   public V put(K var1, V var2) {
      synchronized (this.lock) {
         return this.delegate.put((K)var1, (V)var2);
      }
   }

   @Override
   public V remove(Object var1) {
      synchronized (this.lock) {
         return this.delegate.remove(var1);
      }
   }

   @Override
   public boolean containsKey(Object var1) {
      synchronized (this.lock) {
         return this.delegate.containsKey(var1);
      }
   }

   @Override
   public int size() {
      synchronized (this.lock) {
         return this.delegate.size();
      }
   }

   @Override
   public void clear() {
      synchronized (this.lock) {
         this.delegate.clear();
      }
   }

   @Override
   public V computeIfAbsent(K var1, Function<? super K, ? extends V> var2) {
      synchronized (this.lock) {
         return this.delegate.computeIfAbsent((K)var1, var2);
      }
   }

   @Override
   public Set<Entry<K, V>> entrySet() {
      synchronized (this.lock) {
         return new LinkedHashMap<>(this.delegate).entrySet();
      }
   }
}
