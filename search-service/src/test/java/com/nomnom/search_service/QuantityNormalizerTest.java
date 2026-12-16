package com.nomnom.search_service;

import com.nomnom.UnitOfAccount;
import com.nomnom.search_service.exception.InvalidIngredientQuantityException;
import com.nomnom.search_service.service.impl.QuantityNormalizerImpl;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuantityNormalizerTest {

    private final QuantityNormalizerImpl normalizer = new QuantityNormalizerImpl();

    @ParameterizedTest
    @CsvSource({"GRAM, 1.5, 1500", "LITER, 0.25, 250000", "GLASSES, 1, 250000", "TEASPOONS, 50, 250000"})
    void normalizesEachUnitToAnIntegerAmount(UnitOfAccount unit, BigDecimal quantity, long expected) {
        assertEquals(expected, normalizer.normalize(7L, quantity, unit));
    }

    @ParameterizedTest
    @MethodSource("invalidQuantities")
    void rejectsInvalidIngredientData(Long id, BigDecimal quantity, UnitOfAccount unit) {
        assertThrows(InvalidIngredientQuantityException.class, () -> normalizer.normalize(id, quantity, unit));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.0001", "9223372036854776"})
    void rejectsQuantitiesThatCannotBeRepresentedExactly(String quantity) {
        assertThrows(InvalidIngredientQuantityException.class,
                () -> normalizer.normalize(7L, new BigDecimal(quantity), UnitOfAccount.GRAM));
    }

    private static Stream<Arguments> invalidQuantities() {
        return Stream.of(
                Arguments.of(null, BigDecimal.ONE, UnitOfAccount.GRAM),
                Arguments.of(0L, BigDecimal.ONE, UnitOfAccount.GRAM),
                Arguments.of(7L, null, UnitOfAccount.GRAM),
                Arguments.of(7L, BigDecimal.ZERO, UnitOfAccount.GRAM),
                Arguments.of(7L, BigDecimal.ONE, null)
        );
    }
}
