package com.gastos.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class ConvertersTest {

    @Test
    void datesAreStoredAsIsoText() {
        LocalDateConverter converter = new LocalDateConverter();

        assertThat(converter.convertToDatabaseColumn(LocalDate.of(2028, 2, 29))).isEqualTo("2028-02-29");
        assertThat(converter.convertToEntityAttribute("2026-01-05")).isEqualTo(LocalDate.of(2026, 1, 5));
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void monthsAreStoredAsIsoText() {
        YearMonthConverter converter = new YearMonthConverter();

        assertThat(converter.convertToDatabaseColumn(YearMonth.of(2026, 1))).isEqualTo("2026-01");
        assertThat(converter.convertToEntityAttribute("2026-12")).isEqualTo(YearMonth.of(2026, 12));
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }
}
