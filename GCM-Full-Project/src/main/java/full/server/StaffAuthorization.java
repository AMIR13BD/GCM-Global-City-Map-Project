package full.server;

import common.protocol.Response;
import full.protocol.FullRequest;

import java.util.function.Predicate;

/** Server-side checks tied to {@link FullRequest#getStaffActorUserId()}. */
public final class StaffAuthorization {

    private StaffAuthorization() {}

    public static Response requireActor(FullRequest req) {
        if (req == null || req.getStaffActorUserId() <= 0) {
            return new Response(false, null, "Sign in again (staff session required).");
        }
        return null;
    }

    public static Response requireRole(FullRequest req, StaffRole role, Predicate<StaffRole> allowed) {
        Response a = requireActor(req);
        if (a != null) {
            return a;
        }
        if (role == null || !allowed.test(role)) {
            return new Response(false, null, "Not allowed for your role.");
        }
        return null;
    }

    public static Response forbidden() {
        return new Response(false, null, "Not allowed for your role.");
    }
}
