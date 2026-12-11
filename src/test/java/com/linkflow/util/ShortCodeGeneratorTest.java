package com.linkflow.util;

import com.linkflow.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ShortCodeGeneratorTest {

    private final ShortCodeGenerator generator = new ShortCodeGenerator(TestFixtures.properties());

    @Test
    void generatesBase62CodesOfConfiguredLength() {
        assertThat(generator.generate()).hasSize(7).matches("^[0-9A-Za-z]+$");
    }

    @Test
    void generatesDistinctCodes() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 10_000; i++) {
            codes.add(generator.generate());
        }
        assertThat(codes).hasSize(10_000);
    }
}
