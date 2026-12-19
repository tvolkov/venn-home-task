package ca.venn.velocity.file;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
class LoadFileRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LoadFileRunner.class);

    private final LoadFileProcessor processor;
    private final LoadFiles files;

    LoadFileRunner(LoadFileProcessor processor, LoadFiles files) {
        this.processor = processor;
        this.files = files;
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        log.info("Processing started: input={} output={}", files.input(), files.output());
        ProcessingSummary summary = processor.process(files.input(), files.output());
        log.info("Processing finished: lines={} accepted={} declined={} duplicates={} invalid={}",
                summary.lines(), summary.accepted(), summary.declined(), summary.duplicates(), summary.invalid());
    }
}
