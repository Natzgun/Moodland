package com.moodland.domain;

import com.moodland.domain.compatibility.VersionPredicate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VersionPredicateTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "*            | 26.1.2        | true",
            "~26.1-       | 26.1.2        | true",
            "~26.1        | 26.2          | false",
            "26.1.x       | 26.1.2        | true",
            "26.1.x       | 26.1          | true",
            "26.1.x       | 26.2          | false",
            ">=26.1-      | 26.3          | true",
            ">=1.20.6     | 26.1.2        | true",
            "<26.2        | 26.2          | false",
            "<=1.10.8     | 1.10.9+mc26.1 | false",
            ">=26.1 <26.2 | 26.1.2        | true",
            "0.8.x        | 0.8.9+mc26.1  | true",
            "^1.2.0       | 1.9.0         | true",
            "^1.2.0       | 2.0.0         | false",
            "26.1.2       | 26.1.2        | true",
            ">=26.2       | 26.2-rc-2     | false",
            "[1.21.1,1.21.2) | 1.21.1     | true",
            "[1.21.1,1.21.2) | 1.21.2     | false",
            "[47,)        | 47.2.0        | true",
            "[1.20.1]     | 1.20.1        | true"
    })
    void evaluatesFabricRanges(String range, String version, boolean expected) {
        assertEquals(expected, VersionPredicate.matchesAny(List.of(range), version));
    }
}
