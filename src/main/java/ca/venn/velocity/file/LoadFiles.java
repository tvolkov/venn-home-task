package ca.venn.velocity.file;

import java.nio.file.Path;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("velocity.files")
public record LoadFiles(Path input, Path output) {
}
