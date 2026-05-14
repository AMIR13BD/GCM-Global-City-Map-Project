package common.protocol;

import java.io.Serializable;

public class Response implements Serializable {

    private final boolean success;
    private final Object data;
    private final String message;

    public Response(boolean success, Object data, String message) {
        this.success = success;
        this.data = data;
        this.message = message;
    }

    public boolean isSuccess() {
        return success;
    }

    public Object getData() {
        return data;
    }

    public String getMessage() {
        return message;
    }
    @Override
    public String toString() {
        return "Response{" +
                "success=" + success +
                ", data=" + data +
                ", message='" + message + '\'' +
                '}';
    }

}
