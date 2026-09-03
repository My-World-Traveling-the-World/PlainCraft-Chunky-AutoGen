/*
 * Decompiled with CFR 0.152.
 */
package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class RegionStateBarrier {
    private Phase phase = Phase.LOADING;
    private CompletableFuture<Void> flushed = new CompletableFuture();

    public synchronized Ticket acquire() {
        if (this.phase == Phase.FLUSHED) {
            return new Ticket(false, CompletableFuture.completedFuture(null));
        }
        if (this.phase == Phase.DETECTING || this.phase == Phase.READY) {
            return new Ticket(false, this.flushed);
        }
        this.phase = Phase.DETECTING;
        return new Ticket(true, this.flushed);
    }

    public synchronized void ready() {
        if (this.phase == Phase.DETECTING) {
            this.phase = Phase.READY;
        }
    }

    public synchronized void flushed() {
        this.phase = Phase.FLUSHED;
        this.flushed.complete(null);
    }

    public synchronized void existingMarker() {
        this.phase = Phase.FLUSHED;
        this.flushed.complete(null);
    }

    public synchronized void failed(Throwable throwable) {
        CompletableFuture<Void> completableFuture = this.flushed;
        this.phase = Phase.LOADING;
        this.flushed = new CompletableFuture();
        completableFuture.completeExceptionally(throwable);
    }

    public synchronized Phase phase() {
        return this.phase;
    }

    public static enum Phase {
        LOADING,
        DETECTING,
        READY,
        FLUSHED;

    }

    public record Ticket(boolean owner, CompletableFuture<Void> completion) {
        public void await() {
            try {
                this.completion.join();
            }
            catch (CompletionException completionException) {
                Throwable throwable = completionException.getCause();
                if (throwable instanceof RuntimeException) {
                    RuntimeException runtimeException = (RuntimeException)throwable;
                    throw runtimeException;
                }
                if (throwable instanceof Error) {
                    Error error = (Error)throwable;
                    throw error;
                }
                throw completionException;
            }
        }
    }
}

