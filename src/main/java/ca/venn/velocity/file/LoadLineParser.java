package ca.venn.velocity.file;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import ca.venn.velocity.load.LoadRequest;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Component
class LoadLineParser {

    private static final int MAX_ID_LENGTH = 64;
    private static final Pattern AMOUNT = Pattern.compile("\\$(\\d{1,17}\\.\\d{2})");
    private static final Pattern FOUR_DIGIT_YEAR = Pattern.compile("\\d{4}-.*");

    private final JsonMapper jsonMapper;

    LoadLineParser(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    LoadRequest parse(String line) {
        LoadPayload payload = readPayload(line);
        return new LoadRequest(
                parseId("id", payload.id()),
                parseId("customer_id", payload.customerId()),
                parseAmount(payload.loadAmount()),
                parseTime(payload.time()));
    }

    private LoadPayload readPayload(String line) {
        LoadPayload payload;
        try {
            payload = jsonMapper.readValue(line, LoadPayload.class);
        } catch (JacksonException e) {
            throw new InvalidLoadException("not a valid JSON object", e);
        }
        if (payload == null) {
            throw new InvalidLoadException("not a valid JSON object");
        }
        return payload;
    }

    private static String parseId(String field, String value) {
        if (value == null || value.isBlank() || value.length() > MAX_ID_LENGTH) {
            throw new InvalidLoadException(field + " must have 1 to " + MAX_ID_LENGTH + " characters");
        }
        return value;
    }

    private static BigDecimal parseAmount(String value) {
        Matcher matcher = AMOUNT.matcher(value == null ? "" : value);
        if (matcher.matches()) {
            BigDecimal amount = new BigDecimal(matcher.group(1));
            if (amount.signum() > 0) {
                return amount;
            }
        }
        throw new InvalidLoadException("load_amount must be positive and look like $123.45");
    }

    private static Instant parseTime(String value) {
        String message = "time must look like 2018-01-01T00:00:00Z";
        if (value == null || !FOUR_DIGIT_YEAR.matcher(value).matches()) {
            throw new InvalidLoadException(message);
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            throw new InvalidLoadException(message, e);
        }
    }
}
