package in.maitraautomobiles.store.cart;

import static org.assertj.core.api.Assertions.assertThat;

import in.maitraautomobiles.store.DatabaseTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class CartRepositoryTest extends DatabaseTest {
    @Autowired CartRepository cart;

    @Test
    void aVehicleIsInACartOnceAndOnlyThatPersonsCart() {
        long asha = addUser("asha@example.com", null);
        long ravi = addUser("ravi@example.com", null);
        long scooter = addVehicle("S1 X", 1);
        cart.add(asha, scooter);
        cart.add(asha, scooter);
        cart.add(ravi, scooter);
        assertThat(number("select count(*) from cart_items")).isEqualTo(2);
        cart.remove(asha, scooter);
        assertThat(number("select user_id from cart_items")).isEqualTo(ravi);
    }
}
