package full.dto;

import java.io.Serializable;

public class SetStaffRolePayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int targetUserId;
    /** EMPLOYEE, MANAGER, CONTENT_MANAGER, AGENT */
    private final String newRole;

    public SetStaffRolePayload(int targetUserId, String newRole) {
        this.targetUserId = targetUserId;
        this.newRole = newRole != null ? newRole : "EMPLOYEE";
    }

    public int getTargetUserId() {
        return targetUserId;
    }

    public String getNewRole() {
        return newRole;
    }
}
