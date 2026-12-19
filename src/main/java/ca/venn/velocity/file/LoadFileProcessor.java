package ca.venn.velocity.file;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ca.venn.velocity.load.LoadDecision;
import ca.venn.velocity.load.LoadRequest;
import ca.venn.velocity.load.LoadService;
import tools.jackson.databind.json.JsonMapper;

@Component
class LoadFileProcessor {

    private static final Logger log = LoggerFactory.getLogger(LoadFileProcessor.class);

    private final LoadLineParser parser;
    private final LoadService loadService;
    private final JsonMapper jsonMapper;

    LoadFileProcessor(LoadLineParser parser, LoadService loadService, JsonMapper jsonMapper) {
        this.parser = parser;
        this.loadService = loadService;
        this.jsonMapper = jsonMapper;
    }

    ProcessingSummary process(Path input, Path output) throws IOException {
        long lines = 0;
        long accepted = 0;
        long declined = 0;
        long duplicates = 0;
        long invalid = 0;

        try (BufferedReader reader = Files.newBufferedReader(input);
             BufferedWriter writer = Files.newBufferedWriter(output)) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines++;
                LoadRequest request;
                try {
                    request = parser.parse(line);
                } catch (InvalidLoadException e) {
                    log.warn("Line {} skipped: {}", lines, e.getMessage());
                    invalid++;
                    continue;
                }

                Optional<LoadDecision> decision = loadService.process(request);
                if (decision.isEmpty()) {
                    duplicates++;
                    continue;
                }
                if (decision.get().accepted()) {
                    accepted++;
                } else {
                    declined++;
                }
                writer.write(jsonMapper.writeValueAsString(LoadResponse.of(decision.get())));
                writer.write('\n');
            }
        }
        return new ProcessingSummary(lines, accepted, declined, duplicates, invalid);
    }
}
