package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PhoneTest {
    @ParameterizedTest
    @ValueSource(strings = {"9876543210", " 98765 43210 ", "09876543210", "919876543210", "+91-98765-43210", "+91 98765 43210"})
    void everyUsualWayOfWritingANumberIsTheSameNumber(String typed) {
        assertThat(typed).matches(Phone.PATTERN);
        assertThat(Phone.normalise(typed)).isEqualTo("+919876543210");
        assertThat(Phone.local(typed)).isEqualTo("9876543210");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "12345", "5876543210", "98765432101", "+1 9876543210", "98765abcde", "987654321"})
    void anythingElseIsRefused(String typed) {
        assertThat(typed).doesNotMatch(Phone.PATTERN);
    }

    @Test
    void aNumberThatItselfStartsWith91KeepsItsDigits() {
        assertThat(Phone.normalise("9198765432")).isEqualTo("+919198765432");
        assertThat(Phone.normalise("+91 9198765432")).isEqualTo("+919198765432");
    }
}
