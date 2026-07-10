package in.nyaya.platform;

import java.util.HashMap;
import java.util.Map;

final class ApiSupport {
    private ApiSupport() {}
    static Map<String, Object> params(Object... values) {
        if (values.length % 2 != 0) throw new IllegalArgumentException("params requires key/value pairs");
        var map = new HashMap<String, Object>();
        for (int i = 0; i < values.length; i += 2) map.put((String) values[i], values[i + 1]);
        return map;
    }
}
