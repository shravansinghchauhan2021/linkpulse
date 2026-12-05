package com.linkpulse.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CodeGeneratorTest {

    private final CodeGenerator generator = new CodeGenerator();

    @Test
    void producesBase62CodesOfRequestedLength() {
        assertThat(generator.next()).hasSize(CodeGenerator.DEFAULT_LENGTH).matches("[0-9A-Za-z]+");
        assertThat(generator.next(12)).hasSize(12);
    }

    @Test
    void doesNotRepeatInPractice() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 20_000; i++) {
            seen.add(generator.next());
        }
        assertThat(seen).hasSize(20_000);
    }
}
