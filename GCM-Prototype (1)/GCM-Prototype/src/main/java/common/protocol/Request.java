package common.protocol;

import java.io.Serializable;

public class Request implements Serializable {

    private final RequestType type;
    private final Object payload;

    public Request(RequestType type, Object payload) {
        this.type = type;
        this.payload = payload;
    }

    public RequestType getType() {
        return type;
    }

    public Object getPayload() {
        return payload;
    }
    @Override
    public String toString() {
        return "Request{" +
                "type=" + type +
                ", payload=" + payload +
                '}';
    }
}
