package optima.service;

import java.util.HashMap;
import java.util.Map;

/** Outcome of a confirmed system operation, returned by controllers to their views. */
public class OperationResult {
    private boolean success;
    private String message;
    private String reference;
    private Map<String, Object> data = new HashMap<>();

    private OperationResult() {
    }

    public static OperationResult ok(String reference, Map<String, Object> data) {
        OperationResult r = new OperationResult();
        r.success = true;
        r.reference = reference;
        if (data != null) {
            r.data = new HashMap<>(data);
        }
        return r;
    }

    public static OperationResult fail(String message) {
        OperationResult r = new OperationResult();
        r.success = false;
        r.message = message;
        return r;
    }

    public OperationResult withMessage(String message) {
        this.message = message;
        return this;
    }

    public Object get(String key) {
        return data.get(key);
    }

    public boolean isSuccess() { return success; } public void setSuccess(boolean v) { this.success = v; }
    public String getMessage() { return message; } public void setMessage(String v) { this.message = v; }
    public String getReference() { return reference; } public void setReference(String v) { this.reference = v; }
    public Map<String, Object> getData() { return data; } public void setData(Map<String, Object> v) { this.data = v; }
}
