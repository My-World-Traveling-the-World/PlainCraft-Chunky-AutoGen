package local.plaincraftchunkyautogen;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class RegionStateBarrier {
   private RegionStateBarrier.Phase phase = RegionStateBarrier.Phase.LOADING;
   private CompletableFuture<Void> flushed = new CompletableFuture<>();

   public synchronized RegionStateBarrier.Ticket acquire() {
      if (this.phase == RegionStateBarrier.Phase.FLUSHED) {
         return new RegionStateBarrier.Ticket(false, CompletableFuture.completedFuture(null));
      } else if (this.phase != RegionStateBarrier.Phase.DETECTING && this.phase != RegionStateBarrier.Phase.READY) {
         this.phase = RegionStateBarrier.Phase.DETECTING;
         return new RegionStateBarrier.Ticket(true, this.flushed);
      } else {
         return new RegionStateBarrier.Ticket(false, this.flushed);
      }
   }

   public synchronized void ready() {
      if (this.phase == RegionStateBarrier.Phase.DETECTING) {
         this.phase = RegionStateBarrier.Phase.READY;
      }
   }

   public synchronized void flushed() {
      this.phase = RegionStateBarrier.Phase.FLUSHED;
      this.flushed.complete(null);
   }

   public synchronized void existingMarker() {
      this.phase = RegionStateBarrier.Phase.FLUSHED;
      this.flushed.complete(null);
   }

   public synchronized void failed(Throwable var1) {
      CompletableFuture var2 = this.flushed;
      this.phase = RegionStateBarrier.Phase.LOADING;
      this.flushed = new CompletableFuture<>();
      var2.completeExceptionally(var1);
   }

   public synchronized RegionStateBarrier.Phase phase() {
      return this.phase;
   }

   public static enum Phase {
      LOADING,
      DETECTING,
      READY,
      FLUSHED;
   }

   public static record Ticket(boolean owner, CompletableFuture<Void> completion) {
      public void await() {
         try {
            this.completion.join();
         } catch (CompletionException var4) {
            Throwable var2 = var4.getCause();
            if (var2 instanceof RuntimeException var5) {
               throw var5;
            } else if (var2 instanceof Error var3) {
               throw var3;
            } else {
               throw var4;
            }
         }
      }
   }
}
