package full.dto;

import full.server.StaffRole;

import java.io.Serializable;

public class EmployeeLoginDTO implements Serializable {

    private static final long serialVersionUID = 2L;

    private final int userId;
    private final String email;
    /** EMPLOYEE, MANAGER, CONTENT_MANAGER, AGENT */
    private final String staffRole;

    public EmployeeLoginDTO(int userId, String email, String staffRole) {
        this.userId = userId;
        this.email = email != null ? email : "";
        this.staffRole = staffRole != null && !staffRole.isBlank() ? staffRole : "EMPLOYEE";
    }

    public int getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getStaffRole() {
        return staffRole;
    }

    public StaffRole roleEnum() {
        return StaffRole.parseDb(staffRole);
    }

    /** @deprecated use {@link #roleEnum()}{@code .canApproveMaps()} */
    @Deprecated
    public boolean isContentManager() {
        return roleEnum() == StaffRole.CONTENT_MANAGER;
    }
}
