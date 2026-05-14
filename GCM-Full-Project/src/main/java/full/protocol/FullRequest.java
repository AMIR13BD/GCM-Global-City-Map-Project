package full.protocol;

import java.io.Serializable;

public class FullRequest implements Serializable {

    private static final long serialVersionUID = 2L;

    private final FullRequestType type;
    private final Object payload;
    /** Logged-in staff user performing the action; 0 = anonymous / public catalog calls. */
    private final int staffActorUserId;

    public FullRequest(FullRequestType type, Object payload) {
        this(type, payload, 0);
    }

    public FullRequest(FullRequestType type, Object payload, int staffActorUserId) {
        this.type = type;
        this.payload = payload;
        this.staffActorUserId = staffActorUserId;
    }

    public FullRequestType getType() {
        return type;
    }

    public Object getPayload() {
        return payload;
    }

    public int getStaffActorUserId() {
        return staffActorUserId;
    }

    @Override
    public String toString() {
        return "FullRequest{" + "type=" + type + ", payload=" + payload
                + ", staffActorUserId=" + staffActorUserId + '}';
    }
}
