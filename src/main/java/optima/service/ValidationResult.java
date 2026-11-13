package optima.service;

import java.util.ArrayList;
import java.util.List;

/** Outcome of validating user input: a list of "field: message" errors. */
public class ValidationResult {
    private boolean valid = true;
    private final List<String> errors = new ArrayList<>();

    public void addError(String field, String message) {
        errors.add(field + ": " + message);
        valid = false;
    }

    public void merge(ValidationResult other) {
        if (other != null && !other.isValid()) {
            errors.addAll(other.getErrors());
            valid = false;
        }
    }

    public boolean isValid() {
        return valid;
    }

    public List<String> getErrors() {
        return errors;
    }

    @Override
    public String toString() {
        return valid ? "Valid" : String.join("\n", errors);
    }
}
