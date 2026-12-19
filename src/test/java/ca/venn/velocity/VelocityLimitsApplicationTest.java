package ca.venn.velocity;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
class VelocityLimitsApplicationTest {

    @TempDir
    private static Path dir;

    @DynamicPropertySource
    static void files(DynamicPropertyRegistry registry) {
        registry.add("velocity.files.input", () -> "input.txt");
        registry.add("velocity.files.output", () -> dir.resolve("output.txt"));
    }

    @Test
    void producesExpectedOutputForTheSampleInput() {
        assertThat(dir.resolve("output.txt"))
                .hasSameTextualContentAs(Path.of("src/test/resources/expected-output.txt"));
    }
}
