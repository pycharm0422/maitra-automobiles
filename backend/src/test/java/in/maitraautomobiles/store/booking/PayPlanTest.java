package in.maitraautomobiles.store.booking;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.Samples;
import org.junit.jupiter.api.Test;

class PayPlanTest {
    @Test
    void theCustomerPaysTheAdminsDepositOrTheWholePrice() {
        assertThat(PayPlan.DEPOSIT.amountFor(Samples.vehicle(22, 1))).isEqualTo(5000);
        assertThat(PayPlan.FULL.amountFor(Samples.vehicle(22, 1))).isEqualTo(105000);
    }
}
