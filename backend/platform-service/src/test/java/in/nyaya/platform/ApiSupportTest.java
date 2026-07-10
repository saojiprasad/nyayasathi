package in.nyaya.platform;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApiSupportTest {
    @Test
    void parameterMapAcceptsNullableOptionalFields() {
        var result = ApiSupport.params("required", "value", "optional", null);
        assertThat(result).containsEntry("required", "value").containsKey("optional");
        assertThat(result.get("optional")).isNull();
    }
}
