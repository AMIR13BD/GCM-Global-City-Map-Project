package full.dto;

import java.io.Serializable;

public class StaffUserDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int userId;
    private final String email;
    private final String role;

    public StaffUserDTO(int userId, String email, String role) {
        this.userId = userId;
        this.email = email != null ? email : "";
        this.role = role != null ? role : "EMPLOYEE";
    }

    public int getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }
}
