package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PincodeTest {
    @Test
    void aPinCodeHasSixDigitsAndDoesNotStartWithZero() {
        assertThat("411001").matches(Pincode.PATTERN);
        for (String wrong : new String[] {"011001", "41100", "4110011", "41100a", ""}) {
            assertThat(wrong).doesNotMatch(Pincode.PATTERN);
        }
    }
}
