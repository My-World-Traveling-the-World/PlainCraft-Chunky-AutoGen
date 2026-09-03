/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class ChunkyOperatorPolicy {
    private ChunkyOperatorPolicy() {
    }

    public static <T> List<T> onlyOperators(List<T> list, Predicate<T> predicate) {
        ArrayList<T> arrayList = new ArrayList<T>();
        for (T t : list) {
            if (!predicate.test(t)) continue;
            arrayList.add(t);
        }
        return arrayList;
    }
}

