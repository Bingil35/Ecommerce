package com.example.backend.service;

import com.example.backend.dto.request.SubmitProductRequest.OptionInput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class ProductOptionValidationTest {
    @Test
    void normalizesUnicodeWhitespaceAndCombiningAccents() {
        assertThat(ProductOptionValidation.clean("\uFEFF  Ma\u0300u\u00A0\t sa\u0306\u0301c \n"))
                .isEqualTo("Màu sắc");
        assertThat(ProductOptionValidation.clean(null)).isEmpty();
    }

    @Test
    void keysIgnoreCaseButPreserveAccents() {
        assertThat(ProductOptionValidation.key(" ĐỎ ")).isEqualTo("đỏ");
        assertThat(ProductOptionValidation.key("Đỏ")).isNotEqualTo(ProductOptionValidation.key("Do"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n", "\u00A0\u3000"})
    void requiredRejectsBlankValues(String value) {
        assertThatThrownBy(() -> ProductOptionValidation.required(value, "Size"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Size");
    }

    @Test
    void requiredReturnsCleanValue() {
        assertThat(ProductOptionValidation.required("  Extra\tLarge  ", "Size")).isEqualTo("Extra Large");
    }

    @Test
    void rejectsDuplicateNamesAfterUnicodeNormalization() {
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(List.of(
                option("Màu", List.of("Đỏ")), option(" MA\u0300U ", List.of("Xanh")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicateValuesWithinOneOption() {
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(List.of(option("Size", List.of("L", " l ")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void allowsSameValueInDifferentOptionsAndDistinctAccents() {
        assertThatCode(() -> ProductOptionValidation.validateOptions(List.of(
                option("Color", List.of("Do", "Đỏ")), option("Label", List.of("Do")))))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsProductsWithoutOptions() {
        assertThatCode(() -> ProductOptionValidation.validateOptions(null)).doesNotThrowAnyException();
        assertThatCode(() -> ProductOptionValidation.validateOptions(List.of())).doesNotThrowAnyException();
    }

    @Test
    void rejectsNullOption() {
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(Collections.singletonList(null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsMissingValues() {
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(List.of(option("Size", null))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(List.of(option("Size", List.of()))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankOptionNameAndNullValue() {
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(List.of(option(" ", List.of("L")))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProductOptionValidation.validateOptions(List.of(option("Size", Collections.singletonList(null)))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private OptionInput option(String name, List<String> values) {
        OptionInput option = new OptionInput();
        option.setName(name);
        option.setValues(values);
        return option;
    }
}
