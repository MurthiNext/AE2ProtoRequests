package com.murthinext.ae2pr.api.util;

import java.util.ArrayDeque;
import org.jetbrains.annotations.Nullable;

// 可重入的线程本地作用域栈，支持 try-with-resources 与显式 push/pop
public final class ThreadLocalScope<T> {

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }

    private final ThreadLocal<ArrayDeque<T>> stack = ThreadLocal.withInitial(ArrayDeque::new);

    public Scope enter(T value) {
        push(value);
        return this::pop;
    }

    public void push(T value) {
        stack.get().push(value);
    }

    public void pop() {
        ArrayDeque<T> deque = stack.get();
        if (!deque.isEmpty()) {
            deque.pop();
        }
        if (deque.isEmpty()) {
            stack.remove();
        }
    }

    @Nullable
    public T current() {
        ArrayDeque<T> deque = stack.get();
        return deque.isEmpty() ? null : deque.peek();
    }

    public boolean isActive() {
        return !stack.get().isEmpty();
    }

    public void clear() {
        stack.remove();
    }
}
