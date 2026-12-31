package in.maitraautomobiles.store.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RupeesTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"0|₹0", "999|₹999", "5000|₹5,000", "99999|₹99,999", "105000|₹1,05,000", "12345678|₹1,23,45,678"})
    void amountsAreGroupedTheIndianWay(long amount, String written) {
        assertThat(Rupees.format(amount)).isEqualTo(written);
    }
}
