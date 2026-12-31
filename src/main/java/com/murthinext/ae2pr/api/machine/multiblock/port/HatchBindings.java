package com.murthinext.ae2pr.api.machine.multiblock.port;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

public final class HatchBindings<V> {

    private final Map<ControllerHost, V> hosts = new LinkedHashMap<>();

    public boolean canAttach(ControllerHost host, HatchSharePolicy policy) {
        if (host == null || host.isControllerRemoved()) {
            return false;
        }
        if (policy != HatchSharePolicy.FORBIDDEN) {
            return true;
        }
        return activeOther(host) == null;
    }

    public boolean attach(ControllerHost host, HatchSharePolicy policy) {
        pruneInactive();
        if (!canAttach(host, policy) || hosts.containsKey(host)) {
            return false;
        }
        hosts.put(host, null);
        return true;
    }

    public boolean put(ControllerHost host, @Nullable V value, HatchSharePolicy policy) {
        pruneInactive();
        if (!canAttach(host, policy)) {
            return false;
        }
        boolean added = !hosts.containsKey(host);
        hosts.put(host, value);
        return added;
    }

    public void setValue(ControllerHost host, @Nullable V value) {
        if (hosts.containsKey(host)) {
            hosts.put(host, value);
        }
    }

    public boolean detach(ControllerHost host) {
        if (!hosts.containsKey(host)) {
            return false;
        }
        hosts.remove(host);
        return true;
    }

    public boolean contains(ControllerHost host) {
        return hosts.containsKey(host);
    }

    @Nullable
    public V value(ControllerHost host) {
        return hosts.get(host);
    }

    public boolean isEmpty() {
        return hosts.isEmpty();
    }

    public Set<ControllerHost> hosts() {
        return Collections.unmodifiableSet(hosts.keySet());
    }

    public void clear() {
        hosts.clear();
    }

    public void pruneInactive() {
        hosts.entrySet().removeIf(entry -> {
            ControllerHost host = entry.getKey();
            return host.isControllerRemoved() || !host.isFormed();
        });
    }

    @Nullable
    private ControllerHost activeOther(ControllerHost host) {
        for (ControllerHost bound : hosts.keySet()) {
            if (bound != host && !bound.isControllerRemoved() && bound.isFormed()) {
                return bound;
            }
        }
        return null;
    }
}
