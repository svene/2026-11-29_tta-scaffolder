package org.acme.shop.cross.pong;

import org.acme.shop.cross.ping.Ping;

/** Planted violation: the other half of the cycle cross.ping -> cross.pong -> cross.ping. */
public final class Pong {
    private Pong() {
    }

    public static int pong(int n) {
        return n <= 0 ? 0 : Ping.ping(n - 1);
    }
}
