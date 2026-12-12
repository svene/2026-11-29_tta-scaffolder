package org.acme.shop.cross.ping;

import org.acme.shop.cross.pong.Pong;

/** Planted violation: half of a cycle between two cross slices, each dependency allowed on its own. */
public final class Ping {
    private Ping() {
    }

    public static int ping(int n) {
        return n <= 0 ? 0 : Pong.pong(n - 1);
    }
}
