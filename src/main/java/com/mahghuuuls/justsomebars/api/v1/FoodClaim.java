package com.mahghuuuls.justsomebars.api.v1;

/** A client-thread lease. Closing a rejected or stale claim has no effect. */
public interface FoodClaim extends AutoCloseable {
    boolean active();
    @Override void close();

    FoodClaim REJECTED = new FoodClaim() {
        public boolean active() { return false; }
        public void close() {}
    };
}
