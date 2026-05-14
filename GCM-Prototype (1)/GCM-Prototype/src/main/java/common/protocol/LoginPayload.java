package common.protocol;

import java.io.Serializable;

public class LoginPayload implements Serializable {
    private final String email;
    private final String password;

    public LoginPayload(String email, String password) {
        this.email = email;
        this.password = password;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }
}
