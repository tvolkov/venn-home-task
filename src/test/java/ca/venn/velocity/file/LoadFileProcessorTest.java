package ca.venn.velocity.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessResourceFailureException;

import ca.venn.velocity.load.LoadDecision;
import ca.venn.velocity.load.LoadService;
import tools.jackson.databind.json.JsonMapper;

class LoadFileProcessorTest {

    private static final String FIRST = """
            {"id":"1","customer_id":"42","load_amount":"$10.00","time":"2018-01-01T00:00:00Z"}""";
    private static final String SECOND = """
            {"id":"2","customer_id":"42","load_amount":"$10.00","time":"2018-01-01T01:00:00Z"}""";

    @TempDir
    private Path dir;

    private final LoadService loadService = mock(LoadService.class);
    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final LoadFileProcessor processor =
            new LoadFileProcessor(new LoadLineParser(jsonMapper), loadService, jsonMapper);

    private Path input;
    private Path output;

    @BeforeEach
    void setUp() {
        input = dir.resolve("input.txt");
        output = dir.resolve("output.txt");
        when(loadService.process(any()))
                .thenAnswer(call -> Optional.of(new LoadDecision(call.getArgument(0), Optional.empty())));
    }

    @Test
    void skipsInvalidLinesAndContinues() throws IOException {
        Files.writeString(input, String.join("\n", FIRST, "broken", "", SECOND));

        ProcessingSummary summary = processor.process(input, output);

        assertThat(summary).isEqualTo(new ProcessingSummary(4, 2, 0, 0, 2));
        assertThat(output).hasContent("""
                {"id":"1","customer_id":"42","accepted":true}
                {"id":"2","customer_id":"42","accepted":true}
                """);
    }

    @Test
    void writesNothingForDuplicates() throws IOException {
        Files.writeString(input, FIRST);
        when(loadService.process(any())).thenReturn(Optional.empty());

        assertThat(processor.process(input, output)).isEqualTo(new ProcessingSummary(1, 0, 0, 1, 0));
        assertThat(output).isEmptyFile();
    }

    @Test
    void stopsOnDatabaseError() throws IOException {
        Files.writeString(input, FIRST);
        when(loadService.process(any())).thenThrow(new DataAccessResourceFailureException("database is down"));

        assertThatExceptionOfType(DataAccessResourceFailureException.class)
                .isThrownBy(() -> processor.process(input, output));
    }

    @Test
    void missingInputDoesNotTouchExistingOutput() throws IOException {
        Files.writeString(output, "previous run");

        assertThatExceptionOfType(NoSuchFileException.class).isThrownBy(() -> processor.process(input, output));
        assertThat(output).hasContent("previous run");
    }
}
