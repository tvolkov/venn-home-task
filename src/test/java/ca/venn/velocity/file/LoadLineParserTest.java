package ca.venn.velocity.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ca.venn.velocity.load.LoadRequest;
import tools.jackson.databind.json.JsonMapper;

class LoadLineParserTest {

    private static final String TIME = "2018-01-01T00:00:00Z";

    private final LoadLineParser parser = new LoadLineParser(JsonMapper.builder().build());

    @Test
    void parsesValidLine() {
        assertThat(parser.parse(line("1234", "$123.45", TIME)))
                .isEqualTo(new LoadRequest("1234", "42", new BigDecimal("123.45"), Instant.parse(TIME)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "not json", "{\"id\":\"1\"", "{}"})
    void rejectsBrokenOrIncompleteJson(String line) {
        assertInvalid(line);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "123.45", "$123", "$123.4", "$1,234.50", "$-5.00", "$0.00", "USD 5.00",
            "$999999999999999999.00"})
    void rejectsInvalidAmount(String amount) {
        assertInvalid(line("1234", amount, TIME));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2018-01-01", "2018-01-01T00:00:00", "2018-02-30T00:00:00Z",
            "+1000000000-12-31T23:59:59Z"})
    void rejectsInvalidTime(String time) {
        assertInvalid(line("1234", "$123.45", time));
    }

    @Test
    void rejectsBlankOrTooLongId() {
        assertInvalid(line(" ", "$123.45", TIME));
        assertInvalid(line("1".repeat(65), "$123.45", TIME));
    }

    private void assertInvalid(String line) {
        assertThatExceptionOfType(InvalidLoadException.class).isThrownBy(() -> parser.parse(line));
    }

    private static String line(String id, String amount, String time) {
        return """
                {"id":"%s","customer_id":"42","load_amount":"%s","time":"%s"}""".formatted(id, amount, time);
    }
}
