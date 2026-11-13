package optima.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Option lists a view needs to draw a form (departments, roles, categories, ...). */
public class FormData {
    private final Map<String, List<?>> options = new LinkedHashMap<>();

    public void put(String key, List<?> values) {
        options.put(key, values);
    }

    public List<?> get(String key) {
        return options.getOrDefault(key, List.of());
    }

    /** Typed access for views: {@code List<Department> d = form.list("departments");} */
    @SuppressWarnings("unchecked")
    public <T> List<T> list(String key) {
        return (List<T>) get(key);
    }
}
